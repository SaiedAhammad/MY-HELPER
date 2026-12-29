import React, { useEffect, useRef, useState } from 'react';
import {
  AudioLines,
  Copy,
  Download,
  Loader2,
  Mic,
  MicOff,
  Square,
  Trash2,
  Upload,
  Volume2,
} from 'lucide-react';
import { StringResources } from '../../i18n/strings';
import { formatBytes } from '../../utils/format';
import { downsampleTo16kPcmBase64, fileToBase64 } from '../../utils/pcmAudio';

interface TranscribeAudioPanelProps {
  strings: StringResources;
  onShowToast: (msg: string) => void;
}

const TRANSCRIBE_LANGUAGES = [
  { code: '', label: 'Auto-detect language' },
  { code: 'en-US', label: 'English (US)' },
  { code: 'bn-BD', label: 'Bengali (বাংলা)' },
  { code: 'hi-IN', label: 'Hindi (हिन्दी)' },
  { code: 'ar-SA', label: 'Arabic (العربية)' },
  { code: 'es-ES', label: 'Spanish (Español)' },
  { code: 'fr-FR', label: 'French (Français)' },
  { code: 'de-DE', label: 'German (Deutsch)' },
  { code: 'ja-JP', label: 'Japanese (日本語)' },
  { code: 'zh-CN', label: 'Chinese (中文)' },
];

export const TranscribeAudioPanel: React.FC<TranscribeAudioPanelProps> = ({
  strings,
  onShowToast,
}) => {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [subMode, setSubMode] = useState<'live' | 'file'>('live');

  // Live microphone streaming state (gemini-3.5-transcribe-live)
  const [liveLang, setLiveLang] = useState('');
  const [liveStatus, setLiveStatus] = useState<'idle' | 'connecting' | 'live'>('idle');
  const [micLevel, setMicLevel] = useState(0);
  const [finalTranscript, setFinalTranscript] = useState('');
  const [interimTranscript, setInterimTranscript] = useState('');

  // File / pre-recorded transcription state (gemini-3.5-transcribe)
  const [audioFile, setAudioFile] = useState<{
    name: string;
    mimeType: string;
    size: number;
    base64: string;
  } | null>(null);
  const [recordingClip, setRecordingClip] = useState(false);
  const [includeTimestamps, setIncludeTimestamps] = useState(false);
  const [languageHint, setLanguageHint] = useState('');
  const [fileLoading, setFileLoading] = useState(false);
  const [fileTranscript, setFileTranscript] = useState('');

  const [error, setError] = useState<string | null>(null);

  const wsRef = useRef<WebSocket | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const inputCtxRef = useRef<AudioContext | null>(null);
  const processorRef = useRef<ScriptProcessorNode | null>(null);
  const sourceNodeRef = useRef<MediaStreamAudioSourceNode | null>(null);
  const isStreamingRef = useRef(false);

  const recorderRef = useRef<MediaRecorder | null>(null);
  const recordChunksRef = useRef<Blob[]>([]);

  const stopLive = () => {
    isStreamingRef.current = false;
    setMicLevel(0);
    setInterimTranscript('');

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

    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }

    if (wsRef.current) {
      try {
        wsRef.current.close();
      } catch {
        // Ignore
      }
      wsRef.current = null;
    }
    setLiveStatus('idle');
  };

  useEffect(() => {
    return () => {
      stopLive();
      if (recorderRef.current && recorderRef.current.state !== 'inactive') {
        recorderRef.current.stop();
      }
    };
  }, []);

  const startLive = async () => {
    setError(null);
    setLiveStatus('connecting');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: {
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true,
        },
      });
      streamRef.current = stream;

      const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const params = new URLSearchParams();
      if (liveLang) params.set('languageCode', liveLang);

      const ws = new WebSocket(`${proto}//${window.location.host}/ws/live-transcribe?${params.toString()}`);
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
            error?: string;
          };
          if (msg.type === 'ready') {
            setLiveStatus('live');
          } else if (msg.type === 'interimTranscript') {
            setInterimTranscript(msg.text || '');
          } else if (msg.type === 'transcript' && msg.text) {
            setInterimTranscript('');
            setFinalTranscript((prev) => `${prev}${prev ? ' ' : ''}${msg.text!.trim()}`);
          } else if (msg.type === 'error' && msg.error) {
            setError(msg.error);
            stopLive();
          } else if (msg.type === 'closed') {
            stopLive();
          }
        } catch {
          // Ignore malformed WS message
        }
      };

      ws.onerror = () => {
        setError(strings.aiToolConnectionError);
        stopLive();
      };

      ws.onclose = () => {
        if (isStreamingRef.current) {
          stopLive();
        }
      };
    } catch (err) {
      setError(err instanceof Error ? err.message : strings.aiMicPermissionError);
      stopLive();
    }
  };

  const handleAudioFileSelected = async (chosen: File | undefined | null) => {
    if (!chosen) return;
    setError(null);
    if (chosen.size > 45 * 1024 * 1024) {
      setError('Audio file must be 45 MB or smaller.');
      return;
    }
    try {
      const base64 = await fileToBase64(chosen);
      setAudioFile({
        name: chosen.name,
        mimeType: chosen.type || 'audio/mpeg',
        size: chosen.size,
        base64,
      });
      setFileTranscript('');
    } catch {
      setError('Could not read the audio file.');
    }
  };

  const toggleRecordClip = async () => {
    if (recordingClip) {
      recorderRef.current?.stop();
      setRecordingClip(false);
      return;
    }
    setError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const mimeType = MediaRecorder.isTypeSupported('audio/webm;codecs=opus')
        ? 'audio/webm;codecs=opus'
        : MediaRecorder.isTypeSupported('audio/webm')
          ? 'audio/webm'
          : 'audio/mp4';
      const recorder = new MediaRecorder(stream, { mimeType });
      recordChunksRef.current = [];

      recorder.ondataavailable = (ev) => {
        if (ev.data.size > 0) recordChunksRef.current.push(ev.data);
      };
      recorder.onstop = async () => {
        stream.getTracks().forEach((t) => t.stop());
        const blob = new Blob(recordChunksRef.current, { type: mimeType.split(';')[0] });
        if (blob.size > 0) {
          const base64 = await fileToBase64(blob);
          const ext = mimeType.includes('mp4') ? 'm4a' : 'webm';
          setAudioFile({
            name: `recording-${Date.now()}.${ext}`,
            mimeType: blob.type,
            size: blob.size,
            base64,
          });
          setFileTranscript('');
        }
      };

      recorderRef.current = recorder;
      recorder.start();
      setRecordingClip(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : strings.aiMicPermissionError);
    }
  };

  const runFileTranscription = async () => {
    if (!audioFile) return;
    setFileLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/ai/transcribe-audio', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fileName: audioFile.name,
          mimeType: audioFile.mimeType,
          data: audioFile.base64,
          includeTimestamps,
          languageHint: languageHint.trim() || undefined,
        }),
      });
      const payload = (await res.json()) as { transcript?: string; error?: string };
      if (!res.ok) {
        throw new Error(payload?.error || `Transcription failed (${res.status})`);
      }
      setFileTranscript(payload.transcript || '');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Transcription failed.');
    } finally {
      setFileLoading(false);
    }
  };

  const activeText =
    subMode === 'live'
      ? `${finalTranscript}${interimTranscript ? `${finalTranscript ? ' ' : ''}${interimTranscript}` : ''}`
      : fileTranscript;

  const downloadTranscriptTxt = () => {
    if (!activeText.trim()) return;
    const blob = new Blob([activeText], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `transcript-${Date.now()}.txt`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 5000);
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-11 h-11 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
              <AudioLines className="w-5 h-5 app-accent-text" />
            </div>
            <div className="min-w-0">
              <h2 className="text-base sm:text-lg font-extrabold">{strings.aiTranscribeTitle}</h2>
              <p className="text-xs app-muted">{strings.aiTranscribeDesc}</p>
            </div>
          </div>

          <div className="flex items-center gap-1 p-1 rounded-2xl app-surface-bg border border-[var(--app-border)]">
            <button
              type="button"
              onClick={() => {
                setSubMode('live');
                setError(null);
              }}
              className={`min-h-[36px] px-3.5 rounded-xl text-xs font-bold cursor-pointer ${
                subMode === 'live'
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-muted'
              }`}
            >
              {strings.aiTranscribeLiveTab}
            </button>
            <button
              type="button"
              onClick={() => {
                stopLive();
                setSubMode('file');
                setError(null);
              }}
              className={`min-h-[36px] px-3.5 rounded-xl text-xs font-bold cursor-pointer ${
                subMode === 'file'
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-muted'
              }`}
            >
              {strings.aiTranscribeFileTab}
            </button>
          </div>
        </div>

        {subMode === 'live' ? (
          <div className="space-y-4">
            <div>
              <label className="block text-xs font-bold app-muted mb-1.5">
                {strings.aiSpokenLanguageLabel}
              </label>
              <select
                value={liveLang}
                disabled={liveStatus !== 'idle'}
                onChange={(e) => setLiveLang(e.target.value)}
                className="w-full sm:w-72 min-h-[44px] px-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium disabled:opacity-60"
              >
                {TRANSCRIBE_LANGUAGES.map((lang) => (
                  <option key={lang.code} value={lang.code}>
                    {lang.label}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                disabled={liveStatus === 'connecting'}
                onClick={liveStatus === 'idle' ? startLive : stopLive}
                className={`min-h-[48px] px-6 rounded-2xl text-sm font-bold flex items-center gap-2 cursor-pointer helper-press shadow-md disabled:opacity-60 ${
                  liveStatus === 'live'
                    ? 'bg-rose-600 text-white'
                    : 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                }`}
              >
                {liveStatus === 'connecting' ? (
                  <Loader2 className="w-4 h-4 animate-spin" />
                ) : liveStatus === 'live' ? (
                  <MicOff className="w-4 h-4" />
                ) : (
                  <Mic className="w-4 h-4" />
                )}
                <span>
                  {liveStatus === 'live'
                    ? strings.aiStopLiveBtn
                    : liveStatus === 'connecting'
                      ? strings.aiLiveStatusConnecting
                      : strings.aiStartTranscribeBtn}
                </span>
              </button>

              {liveStatus === 'live' && (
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
            </div>
          </div>
        ) : (
          <div className="space-y-4">
            <input
              ref={fileInputRef}
              type="file"
              accept="audio/*,.mp3,.wav,.m4a,.webm,.ogg,.flac,.aac"
              className="hidden"
              onChange={(e) => {
                handleAudioFileSelected(e.target.files?.[0]);
                e.target.value = '';
              }}
            />

            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="min-h-[46px] px-4 rounded-2xl app-accent-soft text-xs sm:text-sm font-bold flex items-center gap-2 cursor-pointer helper-press"
              >
                <Upload className="w-4 h-4" />
                <span>{strings.aiUploadAudioBtn}</span>
              </button>

              <button
                type="button"
                onClick={toggleRecordClip}
                className={`min-h-[46px] px-4 rounded-2xl text-xs sm:text-sm font-bold flex items-center gap-2 cursor-pointer helper-press ${
                  recordingClip
                    ? 'bg-rose-600 text-white'
                    : 'border border-[var(--app-border)] hover:bg-black/5 dark:hover:bg-white/5'
                }`}
              >
                {recordingClip ? <Square className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
                <span>{recordingClip ? strings.aiStopRecordBtn : strings.aiRecordClipBtn}</span>
              </button>
            </div>

            {audioFile && (
              <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3.5 flex flex-wrap items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm font-bold truncate">{audioFile.name}</p>
                  <p className="text-xs app-muted">
                    {formatBytes(audioFile.size)} · {audioFile.mimeType}
                  </p>
                </div>
                <button
                  type="button"
                  disabled={fileLoading}
                  onClick={runFileTranscription}
                  className="min-h-[42px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center gap-2 cursor-pointer helper-press disabled:opacity-60"
                >
                  {fileLoading ? (
                    <Loader2 className="w-4 h-4 animate-spin" />
                  ) : (
                    <AudioLines className="w-4 h-4" />
                  )}
                  <span>{fileLoading ? strings.aiTranscribing : strings.aiTranscribeBtn}</span>
                </button>
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 items-center">
              <input
                type="text"
                value={languageHint}
                onChange={(e) => setLanguageHint(e.target.value)}
                placeholder={strings.aiLanguageHintPlaceholder}
                className="min-h-[42px] px-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-xs sm:text-sm"
              />
              <label className="flex items-center gap-2.5 text-xs sm:text-sm font-medium cursor-pointer select-none">
                <input
                  type="checkbox"
                  checked={includeTimestamps}
                  onChange={(e) => setIncludeTimestamps(e.target.checked)}
                  className="w-4 h-4 accent-[#147D83]"
                />
                <span>{strings.aiTimestampsOption}</span>
              </label>
            </div>
          </div>
        )}

        {error && (
          <div className="rounded-2xl bg-rose-500/10 border border-rose-500/30 px-4 py-3 text-xs sm:text-sm font-medium text-rose-500">
            {error}
          </div>
        )}
      </div>

      <div className="rounded-3xl app-card border p-5 soft-3d-card min-h-[220px] flex flex-col">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <span className="text-xs font-bold uppercase tracking-wide app-muted">
            {strings.aiTranscriptOutputLabel}
          </span>
          <div className="flex items-center gap-2">
            {activeText.trim() && (
              <>
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard.writeText(activeText).catch(() => undefined);
                    onShowToast(strings.aiCopiedNotice);
                  }}
                  className="px-3 py-1.5 rounded-xl app-accent-soft text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                >
                  <Copy className="w-3.5 h-3.5" />
                  <span>{strings.aiCopyBtn}</span>
                </button>
                <button
                  type="button"
                  onClick={downloadTranscriptTxt}
                  className="px-3 py-1.5 rounded-xl border border-[var(--app-border)] text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                >
                  <Download className="w-3.5 h-3.5" />
                  <span>.txt</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    if (subMode === 'live') {
                      setFinalTranscript('');
                      setInterimTranscript('');
                    } else {
                      setFileTranscript('');
                    }
                  }}
                  className="p-1.5 rounded-xl app-muted hover:text-rose-500 cursor-pointer"
                  aria-label={strings.clear}
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </>
            )}
          </div>
        </div>

        <div className="text-sm leading-relaxed whitespace-pre-wrap flex-1">
          {subMode === 'live' ? (
            finalTranscript || interimTranscript ? (
              <>
                <span>{finalTranscript}</span>
                {interimTranscript && (
                  <span className="app-muted italic">
                    {finalTranscript ? ' ' : ''}
                    {interimTranscript}
                  </span>
                )}
              </>
            ) : (
              <span className="app-muted text-xs">{strings.aiTranscriptLivePlaceholder}</span>
            )
          ) : fileTranscript ? (
            <span>{fileTranscript}</span>
          ) : (
            <span className="app-muted text-xs">{strings.aiTranscriptFilePlaceholder}</span>
          )}
        </div>
      </div>
    </div>
  );
};
