import {
  GoogleGenAI,
  LiveServerMessage,
  Modality,
} from '@google/genai';
import type { IncomingMessage } from 'node:http';
import type { WebSocket, WebSocketServer } from 'ws';

const GEMINI_HEADERS = { 'User-Agent': 'aistudio-build' };

export const ai = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  httpOptions: { headers: GEMINI_HEADERS },
});

export const liveAi = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  apiVersion: 'v1beta',
  httpOptions: { headers: GEMINI_HEADERS },
});

export const audioAi = new GoogleGenAI({
  apiKey: process.env.GEMINI_API_KEY,
  apiVersion: 'v1beta',
  httpOptions: { headers: GEMINI_HEADERS },
});

const SUPPORTED_DOC_MIMES = new Set([
  'application/pdf',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  'application/vnd.openxmlformats-officedocument.presentationml.presentation',
]);

const SUPPORTED_AUDIO_MIMES = new Set([
  'audio/mpeg',
  'audio/mp3',
  'audio/wav',
  'audio/x-wav',
  'audio/wave',
  'audio/webm',
  'audio/ogg',
  'audio/mp4',
  'audio/m4a',
  'audio/x-m4a',
  'audio/aac',
  'audio/flac',
]);

const INLINE_BYTE_LIMIT = 14 * 1024 * 1024;
const MAX_UPLOAD_BYTES = 45 * 1024 * 1024;

export function inferDocMimeType(fileName: string, clientMime?: string): string | null {
  const cleanMime = (clientMime || '').split(';')[0].trim().toLowerCase();
  if (SUPPORTED_DOC_MIMES.has(cleanMime)) return cleanMime;
  const ext = fileName.split('.').pop()?.toLowerCase() || '';
  switch (ext) {
    case 'pdf':
      return 'application/pdf';
    case 'docx':
      return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
    case 'xlsx':
      return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
    case 'pptx':
      return 'application/vnd.openxmlformats-officedocument.presentationml.presentation';
    default:
      return null;
  }
}

export function inferAudioMimeType(fileName: string, clientMime?: string): string {
  const cleanMime = (clientMime || '').split(';')[0].trim().toLowerCase();
  if (SUPPORTED_AUDIO_MIMES.has(cleanMime)) {
    if (cleanMime === 'audio/mp3') return 'audio/mpeg';
    if (cleanMime === 'audio/x-wav' || cleanMime === 'audio/wave') return 'audio/wav';
    if (cleanMime === 'audio/x-m4a' || cleanMime === 'audio/m4a') return 'audio/mp4';
    return cleanMime;
  }
  const ext = fileName.split('.').pop()?.toLowerCase() || '';
  switch (ext) {
    case 'mp3':
      return 'audio/mpeg';
    case 'wav':
      return 'audio/wav';
    case 'webm':
      return 'audio/webm';
    case 'ogg':
      return 'audio/ogg';
    case 'm4a':
    case 'mp4':
      return 'audio/mp4';
    case 'aac':
      return 'audio/aac';
    case 'flac':
      return 'audio/flac';
    default:
      return 'audio/webm';
  }
}

export function formatGeminiApiError(err: unknown): { status: number; message: string } {
  const raw = err instanceof Error ? err.message : String(err || 'Gemini request failed.');
  const upper = raw.toUpperCase();
  if (!process.env.GEMINI_API_KEY) {
    return {
      status: 500,
      message: 'Gemini API key is missing. Add GEMINI_API_KEY in Settings > Secrets.',
    };
  }
  if (upper.includes('PERMISSION_DENIED') || upper.includes('API_KEY_INVALID') || upper.includes('403')) {
    return {
      status: 403,
      message: 'Gemini API key is invalid or unauthorized. Please check Settings > Secrets.',
    };
  }
  if (upper.includes('RESOURCE_EXHAUSTED') || upper.includes('429')) {
    return {
      status: 429,
      message: 'Rate limit or quota reached. Please wait a moment and try again.',
    };
  }
  if (upper.includes('NOT_FOUND') || upper.includes('404')) {
    return {
      status: 404,
      message: `Gemini model or resource not found: ${raw}`,
    };
  }
  return {
    status: 500,
    message: raw,
  };
}

export async function analyzeDocumentWithHelium(params: {
  fileName: string;
  mimeType: string;
  base64Data: string;
  mode: 'summary' | 'extract' | 'qa';
  question?: string;
  history?: Array<{ role: 'user' | 'assistant'; text: string }>;
}) {
  const buffer = Buffer.from(params.base64Data, 'base64');
  if (buffer.byteLength === 0 || buffer.byteLength > MAX_UPLOAD_BYTES) {
    throw new Error('File must be between 1 byte and 45 MB.');
  }

  let uploadedFileName: string | null = null;

  try {
    let documentBlock:
      | { type: 'document'; mime_type: string; data: string }
      | { type: 'document'; mime_type: string; uri: string };

    if (buffer.byteLength <= INLINE_BYTE_LIMIT) {
      documentBlock = {
        type: 'document',
        mime_type: params.mimeType,
        data: params.base64Data,
      };
    } else {
      const uploaded = await ai.files.upload({
        file: new Blob([buffer], { type: params.mimeType }),
        config: {
          mimeType: params.mimeType,
          displayName: params.fileName.slice(0, 120),
        },
      });
      if (!uploaded.uri) {
        throw new Error('Failed to upload large document to Gemini Files API.');
      }
      uploadedFileName = uploaded.name || null;
      documentBlock = {
        type: 'document',
        mime_type: uploaded.mimeType || params.mimeType,
        uri: uploaded.uri,
      };
    }

    if (params.mode === 'extract') {
      const interaction = await ai.interactions.create({
        model: 'gemini-helium',
        input: [
          documentBlock,
          {
            type: 'text',
            text:
              params.question?.trim() ||
              'Extract all important structured data, key entities, metrics/tables, dates, and action items strictly grounded in this uploaded file.',
          },
        ],
        system_instruction:
          'You are a precise document extraction analyst. Return strictly factual data grounded only in the provided file.',
        response_format: {
          type: 'text',
          mime_type: 'application/json',
          schema: {
            type: 'object',
            properties: {
              documentTitle: { type: 'string', description: 'Inferred or stated title of the document.' },
              documentType: { type: 'string', description: 'Category such as report, invoice, spreadsheet, presentation, contract, or notes.' },
              summary: { type: 'string', description: 'Concise overview grounded in the document.' },
              keyMetrics: {
                type: 'array',
                items: {
                  type: 'object',
                  properties: {
                    label: { type: 'string' },
                    value: { type: 'string' },
                  },
                  required: ['label', 'value'],
                },
              },
              entities: {
                type: 'array',
                items: { type: 'string' },
                description: 'Important people, organizations, products, or dates found in the file.',
              },
              actionItems: {
                type: 'array',
                items: { type: 'string' },
              },
              tablesOrRecords: {
                type: 'array',
                items: {
                  type: 'object',
                  properties: {
                    section: { type: 'string' },
                    details: { type: 'string' },
                  },
                  required: ['section', 'details'],
                },
              },
            },
            required: ['documentTitle', 'documentType', 'summary', 'keyMetrics', 'entities', 'actionItems', 'tablesOrRecords'],
          },
        },
        store: false,
      });

      const rawJson = interaction.output_text?.trim() || '{}';
      return {
        mode: 'extract' as const,
        structured: JSON.parse(rawJson),
        rawText: rawJson,
      };
    }

    const historyText = (params.history || [])
      .slice(-6)
      .map((m) => `${m.role === 'user' ? 'User' : 'Assistant'}: ${m.text}`)
      .join('\n');

    const prompt =
      params.mode === 'summary'
        ? 'Provide a clear, well-structured summary of this file: 1) One-sentence overview, 2) Key points & findings (bulleted), 3) Notable figures, dates, or conclusions strictly grounded in the file.'
        : `${historyText ? `Previous conversation:\n${historyText}\n\n` : ''}Answer this question strictly grounded in the uploaded file. If the answer is not present in the file, state that clearly.\n\nQuestion: ${params.question?.trim() || 'What is in this document?'}`;

    const interaction = await ai.interactions.create({
      model: 'gemini-helium',
      input: [
        documentBlock,
        {
          type: 'text',
          text: prompt,
        },
      ],
      system_instruction:
        'You are a careful document analyst. Base every statement strictly on the uploaded document. Do not fabricate facts outside the file.',
      store: false,
    });

    return {
      mode: params.mode,
      answer: interaction.output_text?.trim() || 'No response generated.',
    };
  } finally {
    if (uploadedFileName) {
      ai.files.delete({ name: uploadedFileName }).catch(() => undefined);
    }
  }
}

export async function transcribeAudioFile(params: {
  fileName: string;
  mimeType: string;
  base64Data: string;
  includeTimestamps?: boolean;
  languageHint?: string;
}) {
  const buffer = Buffer.from(params.base64Data, 'base64');
  if (buffer.byteLength === 0 || buffer.byteLength > MAX_UPLOAD_BYTES) {
    throw new Error('Audio file must be between 1 byte and 45 MB.');
  }

  let uploadedFileName: string | null = null;
  try {
    let audioBlock:
      | { type: 'audio'; mime_type: string; data: string }
      | { type: 'audio'; mime_type: string; uri: string };

    if (buffer.byteLength <= INLINE_BYTE_LIMIT) {
      audioBlock = {
        type: 'audio',
        data: params.base64Data,
        mime_type: params.mimeType,
      };
    } else {
      const uploaded = await audioAi.files.upload({
        file: new Blob([buffer], { type: params.mimeType }),
        config: {
          mimeType: params.mimeType,
          displayName: params.fileName.slice(0, 120),
        },
      });
      if (!uploaded.uri) {
        throw new Error('Failed to upload large audio file.');
      }
      uploadedFileName = uploaded.name || null;
      audioBlock = {
        type: 'audio',
        uri: uploaded.uri,
        mime_type: uploaded.mimeType || params.mimeType,
      };
    }

    const hintParts = ['Transcribe this audio verbatim with proper punctuation.'];
    if (params.languageHint?.trim()) {
      hintParts.push(`Primary spoken language hint: ${params.languageHint.trim()}.`);
    }
    if (params.includeTimestamps) {
      hintParts.push('Include speaker labels and timestamps where speakers change or at natural segments.');
    }

    const interaction = await audioAi.interactions.create({
      model: 'gemini-3.5-transcribe',
      input: [
        audioBlock,
        {
          type: 'text',
          text: hintParts.join(' '),
        },
      ],
      store: false,
    });

    return {
      transcript: interaction.output_text?.trim() || '',
    };
  } finally {
    if (uploadedFileName) {
      audioAi.files.delete({ name: uploadedFileName }).catch(() => undefined);
    }
  }
}

export function attachLiveTranslationBridge(wss: WebSocketServer) {
  wss.on('connection', (clientWs: WebSocket, req: IncomingMessage) => {
    const safeSend = (payload: Record<string, unknown>) => {
      if (clientWs.readyState === clientWs.OPEN) {
        clientWs.send(JSON.stringify(payload));
      }
    };

    if (!process.env.GEMINI_API_KEY) {
      safeSend({ type: 'error', error: 'Gemini API key is missing in server configuration.' });
      clientWs.close();
      return;
    }

    const url = new URL(req.url || '/ws/live-translate', 'http://localhost');
    const targetLanguageCode = (url.searchParams.get('targetLanguageCode') || 'bn').trim() || 'bn';
    const voiceName = (url.searchParams.get('voiceName') || '').trim();
    const echoTargetLanguage = url.searchParams.get('echoTargetLanguage') === 'true';

    let closed = false;

    const sessionPromise = liveAi.live.connect({
      model: 'gemini-4-live-translate',
      config: {
        responseModalities: [Modality.AUDIO],
        inputAudioTranscription: {},
        outputAudioTranscription: {},
        translationConfig: {
          targetLanguageCode,
          echoTargetLanguage,
        },
        ...(voiceName
          ? {
              speechConfig: {
                voiceConfig: {
                  prebuiltVoiceConfig: { voiceName },
                },
              },
            }
          : {}),
      },
      callbacks: {
        onopen: () => {
          safeSend({ type: 'ready' });
        },
        onmessage: (message: LiveServerMessage) => {
          const content = message.serverContent;
          if (content?.inputTranscription?.text) {
            safeSend({ type: 'inputTranscript', text: content.inputTranscription.text });
          }
          if (content?.outputTranscription?.text) {
            safeSend({ type: 'outputTranscript', text: content.outputTranscription.text });
          }
          if (content?.interrupted) {
            safeSend({ type: 'interrupted' });
          }
          for (const part of content?.modelTurn?.parts ?? []) {
            if (part.inlineData?.data) {
              safeSend({ type: 'audio', data: part.inlineData.data });
            }
          }
          if (content?.turnComplete) {
            safeSend({ type: 'turnComplete' });
          }
        },
        onerror: (ev) => {
          const msg = ev?.message || 'Live translation session error.';
          safeSend({ type: 'error', error: msg });
        },
        onclose: () => {
          if (!closed) {
            safeSend({ type: 'closed' });
            clientWs.close();
          }
        },
      },
    });

    sessionPromise.catch((err) => {
      const formatted = formatGeminiApiError(err);
      safeSend({ type: 'error', error: formatted.message });
      if (clientWs.readyState === clientWs.OPEN) {
        clientWs.close();
      }
    });

    clientWs.on('message', (rawData) => {
      if (closed) return;
      try {
        const parsed = JSON.parse(rawData.toString()) as { audio?: string };
        if (!parsed?.audio) return;
        sessionPromise
          .then((session) => {
            if (!closed) {
              session.sendRealtimeInput({
                audio: { data: parsed.audio!, mimeType: 'audio/pcm;rate=16000' },
              });
            }
          })
          .catch(() => undefined);
      } catch {
        // Ignore malformed frame
      }
    });

    clientWs.on('close', () => {
      closed = true;
      sessionPromise
        .then((session) => {
          try {
            session.close();
          } catch {
            // Ignore
          }
        })
        .catch(() => undefined);
    });
  });
}

export function attachLiveTranscriptionBridge(wss: WebSocketServer) {
  wss.on('connection', (clientWs: WebSocket, req: IncomingMessage) => {
    const safeSend = (payload: Record<string, unknown>) => {
      if (clientWs.readyState === clientWs.OPEN) {
        clientWs.send(JSON.stringify(payload));
      }
    };

    if (!process.env.GEMINI_API_KEY) {
      safeSend({ type: 'error', error: 'Gemini API key is missing in server configuration.' });
      clientWs.close();
      return;
    }

    const url = new URL(req.url || '/ws/live-transcribe', 'http://localhost');
    const languageCode = (url.searchParams.get('languageCode') || '').trim();

    let closed = false;

    const sessionPromise = liveAi.live.connect({
      model: 'gemini-3.5-transcribe-live',
      config: {
        responseModalities: [Modality.TEXT],
        inputAudioTranscription: {
          languageCodes: languageCode ? [languageCode] : [],
        },
      },
      callbacks: {
        onopen: () => {
          safeSend({ type: 'ready' });
        },
        onmessage: (message: LiveServerMessage) => {
          const content = message.serverContent;
          if (content?.interimInputTranscription?.text) {
            safeSend({
              type: 'interimTranscript',
              text: content.interimInputTranscription.text,
            });
          }
          if (content?.inputTranscription?.text) {
            safeSend({
              type: 'transcript',
              text: content.inputTranscription.text,
            });
          }
        },
        onerror: (ev) => {
          const msg = ev?.message || 'Live transcription session error.';
          safeSend({ type: 'error', error: msg });
        },
        onclose: () => {
          if (!closed) {
            safeSend({ type: 'closed' });
            clientWs.close();
          }
        },
      },
    });

    sessionPromise.catch((err) => {
      const formatted = formatGeminiApiError(err);
      safeSend({ type: 'error', error: formatted.message });
      if (clientWs.readyState === clientWs.OPEN) {
        clientWs.close();
      }
    });

    clientWs.on('message', (rawData) => {
      if (closed) return;
      try {
        const parsed = JSON.parse(rawData.toString()) as { audio?: string };
        if (!parsed?.audio) return;
        sessionPromise
          .then((session) => {
            if (!closed) {
              session.sendRealtimeInput({
                audio: { data: parsed.audio!, mimeType: 'audio/pcm;rate=16000' },
              });
            }
          })
          .catch(() => undefined);
      } catch {
        // Ignore malformed frame
      }
    });

    clientWs.on('close', () => {
      closed = true;
      sessionPromise
        .then((session) => {
          try {
            session.close();
          } catch {
            // Ignore
          }
        })
        .catch(() => undefined);
    });
  });
}
