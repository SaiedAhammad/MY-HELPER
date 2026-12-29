import React, { useEffect, useRef, useState } from 'react';
import {
  Copy,
  Languages,
  Loader2,
  Mic,
  MicOff,
  Trash2,
  Volume2,
} from 'lucide-react';
import { StringResources } from '../../i18n/strings';
import { downsampleTo16kPcmBase64, Pcm24kPlayer } from '../../utils/pcmAudio';

interface LiveTranslatePanelProps {
  strings: StringResources;
  onShowToast: (msg: string) => void;
}

interface VoiceOption {
  id: string;
  displayName: string;
  gender?: string;
  languageCode?: string;
}

const TARGET_LANGUAGES = [
  { code: 'bn', label: 'Bengali (বাংলা)' },
  { code: 'en', label: 'English' },
  { code: 'es', label: 'Spanish (Español)' },
  { code: 'ar', label: 'Arabic (العربية)' },
  { code: 'hi', label: 'Hindi (हिन्दी)' },
  { code: 'fr', label: 'French (Français)' },
  { code: 'de', label: 'German (Deutsch)' },
  { code: 'ja', label: 'Japanese (日本語)' },
  { code: 'ko', label: 'Korean (한국어)' },
  { code: 'zh', label: 'Chinese (中文)' },
  { code: 'pt', label: 'Portuguese (Português)' },
  { code: 'ru', label: 'Russian (Русский)' },
  { code: 'tr', label: 'Turkish (Türkçe)' },
  { code: 'it', label: 'Italian (Italiano)' },
  { code: 'id', label: 'Indonesian (Bahasa)' },
  { code: 'ur', label: 'Urdu (اردو)' },
];

export const LiveTranslatePanel: React.FC<LiveTranslatePanelProps> = ({
  strings,
  onShowToast,
}) => {
  const [targetLang, setTargetLang] = useState('bn');
  const [voiceName, setVoiceName] = useState('');
  const [voices, setVoices] = useState<VoiceOption[]>([]);
  const [status, setStatus] = useState<'idle' | 'connecting' | 'live'>('idle');
  const [error, setError] = useState<string | null>(null);
  const [micLevel, setMicLevel] = useState(0);
  const [inputText, setInputText] = useState('');
  const [outputText, setOutputText] = useState('');

  const wsRef = useRef<WebSocket | null>(null);
  const mediaStreamRef = useRef<MediaStream | null>(null);
  const inputCtxRef = useRef<AudioContext | null>(null);
  const processorRef = useRef<ScriptProcessorNode | null>(null);
  const sourceNodeRef = useRef<MediaStreamAudioSourceNode | null>(null);
  const playerRef = useRef<Pcm24kPlayer | null>(null);
  const isStreamingRef = useRef(false);

  useEffect(() => {
    fetch('/api/ai/voices')
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (Array.isArray(data?.voices)) {
          setVoices(data.voices);
        }
      })
      .catch(() => undefined);
  }, []);

  const stopSession = () => {
    isStreamingRef.current = false;
    setMicLevel(0);

    try {
      processorRef.current?.disconnect();
    } catch {
      // Ignore
    }
    processorRef.current = null;

    try {
      sourceNodeRef.current?.disconnect();
    } catch {
      // Ignore
    }
    sourceNodeRef.current = null;

    if (inputCtxRef.current && inputCtxRef.current.state !== 'closed') {
      inputCtxRef.current.close().catch(() => undefined);
    }
    inputCtxRef.current = null;

    if (mediaStreamRef.current) {
      mediaStreamRef.current.getTracks().forEach((t) => t.stop());
      mediaStreamRef.current = null;
    }

    if (wsRef.current) {
      try {
        wsRef.current.close();
      } catch {
        // Ignore
      }
      wsRef.current = null;
    }

    playerRef.current?.clearQueue();
    setStatus('idle');
  };

  useEffect(() => {
    return () => {
      stopSession();
      playerRef.current?.dispose();
    };
  }, []);

  const startSession = async () => {
    setError(null);
    setStatus('connecting');

    if (!playerRef.current) {
      playerRef.current = new Pcm24kPlayer();
    }
    playerRef.current.unlock();

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: {
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true,
        },
      });
      mediaStreamRef.current = stream;

      const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const params = new URLSearchParams({
        targetLanguageCode: targetLang,
      });
      if (voiceName) {
        params.set('voiceName', voiceName);
      }

      const ws = new WebSocket(`${proto}//${window.location.host}/ws/live-translate?${params.toString()}`);
      wsRef.current = ws;

      const inputCtx = new AudioContext({ sampleRate: 16000 });
      inputCtxRef.current = inputCtx;
      if (inputCtx.state === 'suspended') {
        await inputCtx.resume();
      }

      const source = inputCtx.createMediaStreamSource(stream);
      sourceNodeRef.current = source;
      const processor = inputCtx.createScriptProcessor(4096, 1, 1);
      processorRef.current = processor;

      source.connect(processor);
      processor.connect(inputCtx.destination);

      processor.onaudioprocess = (event) => {
        if (!isStreamingRef.current) return;
        const activeWs = wsRef.current;
        if (!activeWs || activeWs.readyState !== WebSocket.OPEN) return;

        const channelData = event.inputBuffer.getChannelData(0);
        const { base64, rms } = downsampleTo16kPcmBase64(channelData, inputCtx.sampleRate);
        setMicLevel(Math.min(1, rms * 6));
        activeWs.send(JSON.stringify({ audio: base64 }));
      };

      ws.onopen = () => {
        isStreamingRef.current = true;
      };

      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data) as {
            type?: string;
            text?: string;
            data?: string;
            error?: string;
          };
          if (msg.type === 'ready') {
            setStatus('live');
          } else if (msg.type === 'inputTranscript' && msg.text) {
            setInputText((prev) => `${prev}${prev ? ' ' : ''}${msg.text!.trim()}`);
          } else if (msg.type === 'outputTranscript' && msg.text) {
            setOutputText((prev) => `${prev}${prev ? ' ' : ''}${msg.text!.trim()}`);
          } else if (msg.type === 'audio' && msg.data) {
            playerRef.current?.enqueueBase64Pcm(msg.data);
          } else if (msg.type === 'interrupted') {
            playerRef.current?.clearQueue();
          } else if (msg.type === 'error' && msg.error) {
            setError(msg.error);
            stopSession();
          } else if (msg.type === 'closed') {
            stopSession();
          }
        } catch {
          // Ignore malformed WS message
        }
      };

      ws.onerror = () => {
        setError(strings.aiToolConnectionError);
        stopSession();
      };

      ws.onclose = () => {
        if (isStreamingRef.current) {
          stopSession();
        }
      };
    } catch (err) {
      const msg = err instanceof Error ? err.message : strings.aiMicPermissionError;
      setError(msg);
      stopSession();
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-11 h-11 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
              <Languages className="w-5 h-5 app-accent-text" />
            </div>
            <div className="min-w-0">
              <h2 className="text-base sm:text-lg font-extrabold">{strings.aiLiveTranslateTitle}</h2>
              <p className="text-xs app-muted">{strings.aiLiveTranslateDesc}</p>
            </div>
          </div>

          <span
            className={`px-3 py-1 rounded-full text-[11px] font-bold flex items-center gap-1.5 ${
              status === 'live'
                ? 'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400'
                : status === 'connecting'
                  ? 'bg-amber-500/15 text-amber-600 dark:text-amber-400'
                  : 'app-accent-soft'
            }`}
          >
            <span
              className={`w-2 h-2 rounded-full ${
                status === 'live'
                  ? 'bg-emerald-500 animate-pulse'
                  : status === 'connecting'
                    ? 'bg-amber-500 animate-pulse'
                    : 'bg-current opacity-45'
              }`}
            />
            {status === 'live'
              ? strings.aiLiveStatusActive
              : status === 'connecting'
                ? strings.aiLiveStatusConnecting
                : strings.aiLiveStatusReady}
          </span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-bold app-muted mb-1.5">
              {strings.aiTargetLanguageLabel}
            </label>
            <select
              value={targetLang}
              disabled={status !== 'idle'}
              onChange={(e) => setTargetLang(e.target.value)}
              className="w-full min-h-[44px] px-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium disabled:opacity-60"
            >
              {TARGET_LANGUAGES.map((lang) => (
                <option key={lang.code} value={lang.code}>
                  {lang.label}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-bold app-muted mb-1.5">
              {strings.aiVoiceLabel}
            </label>
            <select
              value={voiceName}
              disabled={status !== 'idle'}
              onChange={(e) => setVoiceName(e.target.value)}
              className="w-full min-h-[44px] px-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium disabled:opacity-60"
            >
              <option value="">{strings.aiVoiceMirrorDefault}</option>
              {voices.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.displayName} {v.gender ? `(${v.gender})` : ''}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-3 pt-1">
          <button
            type="button"
            disabled={status === 'connecting'}
            onClick={status === 'idle' ? startSession : stopSession}
            className={`min-h-[48px] px-6 rounded-2xl text-sm font-bold flex items-center gap-2 cursor-pointer helper-press shadow-md disabled:opacity-60 ${
              status === 'live'
                ? 'bg-rose-600 text-white'
                : 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
            }`}
          >
            {status === 'connecting' ? (
              <Loader2 className="w-4 h-4 animate-spin" />
            ) : status === 'live' ? (
              <MicOff className="w-4 h-4" />
            ) : (
              <Mic className="w-4 h-4" />
            )}
            <span>
              {status === 'live'
                ? strings.aiStopLiveBtn
                : status === 'connecting'
                  ? strings.aiLiveStatusConnecting
                  : strings.aiStartTranslateBtn}
            </span>
          </button>

          {status === 'live' && (
            <div className="flex items-center gap-2 flex-1 min-w-[140px]">
              <Volume2 className="w-4 h-4 app-accent-text shrink-0" />
              <div className="flex-1 h-2 rounded-full bg-black/10 dark:bg-white/10 overflow-hidden">
                <div
                  className="h-full rounded-full bg-[#147D83] dark:bg-[#7FF0E8] transition-all duration-100"
                  style={{ width: `${Math.max(8, Math.round(micLevel * 100))}%` }}
                />
              </div>
            </div>
          )}

          {(inputText || outputText) && (
            <button
              type="button"
              onClick={() => {
                setInputText('');
                setOutputText('');
              }}
              className="min-h-[42px] px-3.5 rounded-2xl border border-[var(--app-border)] text-xs font-semibold app-muted hover:text-rose-500 flex items-center gap-1.5 cursor-pointer helper-press ml-auto"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>{strings.clear}</span>
            </button>
          )}
        </div>

        {error && (
          <div className="rounded-2xl bg-rose-500/10 border border-rose-500/30 px-4 py-3 text-xs sm:text-sm font-medium text-rose-500">
            {error}
          </div>
        )}
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="rounded-3xl app-card border p-5 soft-3d-card flex flex-col min-h-[210px]">
          <div className="flex items-center justify-between gap-2 mb-3">
            <span className="text-xs font-bold uppercase tracking-wide app-muted">
              {strings.aiSpokenInputLabel}
            </span>
            {inputText && (
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard.writeText(inputText).catch(() => undefined);
                  onShowToast(strings.aiCopiedNotice);
                }}
                className="p-1.5 rounded-xl app-muted hover:text-[var(--app-text)] cursor-pointer"
                aria-label="Copy input transcript"
              >
                <Copy className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
          <p className="text-sm leading-relaxed whitespace-pre-wrap flex-1">
            {inputText || (
              <span className="app-muted text-xs">{strings.aiLivePlaceholderInput}</span>
            )}
          </p>
        </div>

        <div className="rounded-3xl app-card border p-5 soft-3d-card flex flex-col min-h-[210px]">
          <div className="flex items-center justify-between gap-2 mb-3">
            <span className="text-xs font-bold uppercase tracking-wide app-accent-text">
              {strings.aiTranslatedOutputLabel}
            </span>
            {outputText && (
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard.writeText(outputText).catch(() => undefined);
                  onShowToast(strings.aiCopiedNotice);
                }}
                className="p-1.5 rounded-xl app-muted hover:text-[var(--app-text)] cursor-pointer"
                aria-label="Copy translation"
              >
                <Copy className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
          <p className="text-sm leading-relaxed whitespace-pre-wrap flex-1">
            {outputText || (
              <span className="app-muted text-xs">{strings.aiLivePlaceholderOutput}</span>
            )}
          </p>
        </div>
      </div>
    </div>
  );
};
