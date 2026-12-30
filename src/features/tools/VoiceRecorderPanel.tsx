import React, { useEffect, useRef, useState } from 'react';
import {
  Check,
  Download,
  Mic,
  Pause,
  Pencil,
  Play,
  Square,
  Trash2,
  X,
} from 'lucide-react';
import {
  RecordingMeta,
  deleteRecordingBlob,
  formatBytes,
  formatDuration,
  getRecordingBlob,
  loadRecordingsMeta,
  saveRecordingBlob,
  saveRecordingsMeta,
} from './vaultStorage';

interface VoiceRecorderPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function pickBestMimeType(): string {
  if (typeof MediaRecorder === 'undefined') return 'audio/webm';
  const candidates = [
    'audio/webm;codecs=opus',
    'audio/webm',
    'audio/mp4',
    'audio/ogg;codecs=opus',
  ];
  return candidates.find((m) => MediaRecorder.isTypeSupported(m)) || '';
}

function extFromMime(mime: string): string {
  if (mime.includes('mp4') || mime.includes('m4a')) return 'm4a';
  if (mime.includes('ogg')) return 'ogg';
  if (mime.includes('wav')) return 'wav';
  return 'webm';
}

export const VoiceRecorderPanel: React.FC<VoiceRecorderPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [recordings, setRecordings] = useState<RecordingMeta[]>(() => loadRecordingsMeta());
  const [status, setStatus] = useState<'idle' | 'recording' | 'paused'>('idle');
  const [elapsedSec, setElapsedSec] = useState(0);
  const [micError, setMicError] = useState<string | null>(null);

  const [playingId, setPlayingId] = useState<string | null>(null);
  const [playingUrl, setPlayingUrl] = useState<string | null>(null);
  const [playbackRate, setPlaybackRate] = useState(1);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [editName, setEditName] = useState('');

  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const chunksRef = useRef<BlobPart[]>([]);
  const timerRef = useRef<number | null>(null);
  const elapsedRef = useRef(0);
  const audioContextRef = useRef<AudioContext | null>(null);
  const analyserRef = useRef<AnalyserNode | null>(null);
  const rafRef = useRef<number | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const audioElRef = useRef<HTMLAudioElement | null>(null);

  elapsedRef.current = elapsedSec;

  const stopVisualization = () => {
    if (rafRef.current) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (audioContextRef.current) {
      audioContextRef.current.close().catch(() => undefined);
      audioContextRef.current = null;
    }
    analyserRef.current = null;
  };

  const cleanupStream = () => {
    if (timerRef.current) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    stopVisualization();
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    mediaRecorderRef.current = null;
  };

  useEffect(() => {
    return () => {
      cleanupStream();
      if (playingUrl) URL.revokeObjectURL(playingUrl);
    };
  }, [playingUrl]);

  useEffect(() => {
    if (audioElRef.current) {
      audioElRef.current.playbackRate = playbackRate;
    }
  }, [playbackRate, playingUrl]);

  const drawWaveform = () => {
    const canvas = canvasRef.current;
    const analyser = analyserRef.current;
    if (!canvas || !analyser) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const bufferLength = analyser.frequencyBinCount;
    const data = new Uint8Array(bufferLength);

    const render = () => {
      if (!analyserRef.current) return;
      analyser.getByteFrequencyData(data);
      const w = canvas.width;
      const h = canvas.height;
      ctx.clearRect(0, 0, w, h);

      const bars = 36;
      const gap = 4;
      const barW = Math.max(3, (w - gap * (bars - 1)) / bars);
      const step = Math.max(1, Math.floor(bufferLength / bars));

      for (let i = 0; i < bars; i++) {
        const val = data[i * step] || 0;
        const barH = Math.max(6, (val / 255) * (h - 10));
        const x = i * (barW + gap);
        const y = (h - barH) / 2;
        const grad = ctx.createLinearGradient(0, y, 0, y + barH);
        grad.addColorStop(0, '#FB7185');
        grad.addColorStop(1, '#E11D48');
        ctx.fillStyle = grad;
        ctx.beginPath();
        ctx.roundRect(x, y, barW, barH, barW / 2);
        ctx.fill();
      }
      rafRef.current = requestAnimationFrame(render);
    };
    render();
  };

  const handleStart = async () => {
    setMicError(null);
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setMicError(
        isBangla
          ? 'এই ব্রাউজারে ভয়েস রেকর্ডিং সাপোর্ট করে না।'
          : 'Voice recording is not supported in this browser.'
      );
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      chunksRef.current = [];

      const mimeType = pickBestMimeType();
      const recorder = mimeType
        ? new MediaRecorder(stream, { mimeType })
        : new MediaRecorder(stream);

      recorder.ondataavailable = (event) => {
        if (event.data && event.data.size > 0) {
          chunksRef.current.push(event.data);
        }
      };

      recorder.onstop = async () => {
        const finalMime = recorder.mimeType || mimeType || 'audio/webm';
        const blob = new Blob(chunksRef.current, { type: finalMime });
        const id = `rec_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
        const countLabel = recordings.length + 1;
        const meta: RecordingMeta = {
          id,
          name: isBangla ? `ভয়েস নোট ${countLabel}` : `Voice Recording ${countLabel}`,
          mimeType: finalMime,
          durationSec: Math.max(1, elapsedRef.current),
          size: blob.size,
          createdAt: Date.now(),
        };
        await saveRecordingBlob(id, blob).catch(() => undefined);
        const next = [meta, ...recordings];
        setRecordings(next);
        saveRecordingsMeta(next);
        cleanupStream();
        setStatus('idle');
        setElapsedSec(0);
        onShowToast(isBangla ? 'ভয়েস রেকর্ডিং সেভ হয়েছে!' : 'Recording saved!');
      };

      mediaRecorderRef.current = recorder;
      recorder.start(250);
      setElapsedSec(0);
      setStatus('recording');

      // Live visualizer
      try {
        const audioCtx = new AudioContext();
        const source = audioCtx.createMediaStreamSource(stream);
        const analyser = audioCtx.createAnalyser();
        analyser.fftSize = 128;
        source.connect(analyser);
        audioContextRef.current = audioCtx;
        analyserRef.current = analyser;
        drawWaveform();
      } catch {
        // Ignore visualizer failure if AudioContext blocked
      }

      timerRef.current = window.setInterval(() => {
        setElapsedSec((prev) => prev + 1);
      }, 1000);
    } catch {
      setMicError(
        isBangla
          ? 'মাইক্রোফোন ব্যবহারের অনুমতি দিন এবং আবার চেষ্টা করুন।'
          : 'Microphone permission is required to record audio.'
      );
      cleanupStream();
    }
  };

  const handlePauseResume = () => {
    const rec = mediaRecorderRef.current;
    if (!rec) return;
    if (status === 'recording' && rec.state === 'recording') {
      rec.pause();
      if (timerRef.current) {
        window.clearInterval(timerRef.current);
        timerRef.current = null;
      }
      setStatus('paused');
    } else if (status === 'paused' && rec.state === 'paused') {
      rec.resume();
      timerRef.current = window.setInterval(() => {
        setElapsedSec((prev) => prev + 1);
      }, 1000);
      setStatus('recording');
    }
  };

  const handleStop = () => {
    const rec = mediaRecorderRef.current;
    if (rec && rec.state !== 'inactive') {
      rec.stop();
    } else {
      cleanupStream();
      setStatus('idle');
    }
  };

  const handlePlay = async (item: RecordingMeta) => {
    if (playingId === item.id) {
      if (playingUrl) URL.revokeObjectURL(playingUrl);
      setPlayingUrl(null);
      setPlayingId(null);
      return;
    }
    const blob = await getRecordingBlob(item.id);
    if (!blob) {
      onShowToast(isBangla ? 'অডিও ফাইল পাওয়া যায়নি।' : 'Audio file not found.');
      return;
    }
    if (playingUrl) URL.revokeObjectURL(playingUrl);
    const url = URL.createObjectURL(blob);
    setPlayingId(item.id);
    setPlayingUrl(url);
  };

  const handleDownload = async (item: RecordingMeta) => {
    const blob = await getRecordingBlob(item.id);
    if (!blob) return;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    const safeName = item.name.replace(/[\\/:*?"<>|]/g, '_').trim() || item.id;
    a.download = `${safeName}.${extFromMime(item.mimeType)}`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
    onShowToast(isBangla ? 'অডিও ডাউনলোড হয়েছে।' : 'Audio downloaded.');
  };

  const handleDelete = async (id: string) => {
    const next = recordings.filter((r) => r.id !== id);
    setRecordings(next);
    saveRecordingsMeta(next);
    await deleteRecordingBlob(id).catch(() => undefined);
    if (playingId === id) {
      if (playingUrl) URL.revokeObjectURL(playingUrl);
      setPlayingUrl(null);
      setPlayingId(null);
    }
    onShowToast(isBangla ? 'রেকর্ডিং মুছে ফেলা হয়েছে।' : 'Recording deleted.');
  };

  const commitRename = (id: string) => {
    const trimmed = editName.trim();
    if (!trimmed) {
      setEditingId(null);
      return;
    }
    const next = recordings.map((r) => (r.id === id ? { ...r, name: trimmed } : r));
    setRecordings(next);
    saveRecordingsMeta(next);
    setEditingId(null);
  };

  return (
    <div className="space-y-5">
      {/* Recorder Stage */}
      <div className="rounded-3xl app-card border p-6 sm:p-8 soft-3d-card flex flex-col items-center text-center">
        <div className="text-4xl sm:text-5xl font-extrabold tracking-tight font-mono tabular-nums">
          {formatDuration(elapsedSec)}
        </div>
        <div className="mt-1.5 text-xs font-semibold app-muted">
          {status === 'recording'
            ? isBangla
              ? 'রেকর্ডিং চলছে...'
              : 'Recording...'
            : status === 'paused'
              ? isBangla
                ? 'বিরতি দেওয়া হয়েছে'
                : 'Paused'
              : isBangla
                ? 'শুরু করতে নিচের মাইকে চাপুন'
                : 'Tap the mic below to start recording'}
        </div>

        <canvas
          ref={canvasRef}
          width={360}
          height={64}
          className="mt-5 w-full max-w-sm h-16 rounded-2xl app-surface-bg border border-[var(--app-border)]"
        />

        {micError && (
          <p className="mt-3 text-xs font-semibold text-rose-500 dark:text-rose-400">{micError}</p>
        )}

        <div className="mt-6 flex items-center justify-center gap-4">
          {status === 'idle' ? (
            <button
              type="button"
              onClick={handleStart}
              aria-label={isBangla ? 'রেকর্ড শুরু' : 'Start Recording'}
              className="w-20 h-20 rounded-full text-white flex items-center justify-center cursor-pointer helper-press transition-transform hover:scale-105"
              style={{
                background: 'linear-gradient(145deg, #FB7185 0%, #E11D48 100%)',
                boxShadow: '0 16px 32px -8px rgba(225, 29, 72, 0.55)',
              }}
            >
              <Mic className="w-8 h-8" strokeWidth={2.2} />
            </button>
          ) : (
            <>
              <button
                type="button"
                onClick={handlePauseResume}
                aria-label={status === 'paused' ? 'Resume' : 'Pause'}
                className="w-14 h-14 rounded-full app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer helper-press"
              >
                {status === 'paused' ? (
                  <Play className="w-6 h-6" />
                ) : (
                  <Pause className="w-6 h-6" />
                )}
              </button>
              <button
                type="button"
                onClick={handleStop}
                aria-label={isBangla ? 'বন্ধ ও সেভ' : 'Stop and Save'}
                className="w-20 h-20 rounded-full text-white flex items-center justify-center cursor-pointer helper-press"
                style={{
                  background: 'linear-gradient(145deg, #FB7185 0%, #BE123C 100%)',
                  boxShadow: '0 16px 32px -8px rgba(190, 18, 60, 0.55)',
                }}
              >
                <Square className="w-7 h-7 fill-white" />
              </button>
            </>
          )}
        </div>
      </div>

      {/* Saved Recordings */}
      <div className="space-y-3">
        <div className="flex items-center justify-between px-1">
          <h3 className="text-sm font-extrabold">
            {isBangla ? 'সংরক্ষিত রেকর্ডিং' : 'Saved Recordings'} ({recordings.length})
          </h3>
          <div className="flex items-center gap-1">
            {[0.75, 1, 1.25, 1.5, 2].map((rate) => (
              <button
                key={rate}
                type="button"
                onClick={() => setPlaybackRate(rate)}
                className={`min-h-[30px] px-2 rounded-lg text-[11px] font-bold tabular-nums cursor-pointer ${
                  playbackRate === rate
                    ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                    : 'app-muted hover:text-current'
                }`}
              >
                {rate}x
              </button>
            ))}
          </div>
        </div>

        {recordings.length === 0 ? (
          <div className="rounded-3xl app-card border p-8 text-center">
            <Mic className="w-8 h-8 mx-auto app-muted opacity-60 mb-2" />
            <p className="text-xs app-muted">
              {isBangla
                ? 'এখনো কোনো ভয়েস রেকর্ডিং নেই।'
                : 'No voice recordings yet.'}
            </p>
          </div>
        ) : (
          <div className="space-y-2.5">
            {recordings.map((item) => {
              const isPlaying = playingId === item.id;
              return (
                <div
                  key={item.id}
                  className="rounded-2xl app-card border p-3.5 space-y-3"
                >
                  <div className="flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3 min-w-0 flex-1">
                      <button
                        type="button"
                        onClick={() => handlePlay(item)}
                        aria-label={isPlaying ? 'Stop playback' : 'Play recording'}
                        className="w-11 h-11 rounded-full bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black flex items-center justify-center shrink-0 cursor-pointer helper-press"
                      >
                        {isPlaying ? (
                          <Square className="w-4 h-4 fill-current" />
                        ) : (
                          <Play className="w-4 h-4 fill-current ml-0.5" />
                        )}
                      </button>

                      <div className="min-w-0 flex-1">
                        {editingId === item.id ? (
                          <div className="flex items-center gap-1.5">
                            <input
                              type="text"
                              value={editName}
                              onChange={(e) => setEditName(e.target.value)}
                              autoFocus
                              onKeyDown={(e) => {
                                if (e.key === 'Enter') commitRename(item.id);
                                if (e.key === 'Escape') setEditingId(null);
                              }}
                              className="flex-1 min-w-0 min-h-[34px] px-2.5 rounded-lg app-surface-bg border border-[var(--app-border)] text-xs font-semibold"
                            />
                            <button
                              type="button"
                              onClick={() => commitRename(item.id)}
                              className="w-8 h-8 rounded-lg app-accent-soft flex items-center justify-center cursor-pointer"
                            >
                              <Check className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => setEditingId(null)}
                              className="w-8 h-8 rounded-lg app-muted flex items-center justify-center cursor-pointer"
                            >
                              <X className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        ) : (
                          <>
                            <div className="text-sm font-bold truncate">{item.name}</div>
                            <div className="text-[11px] app-muted tabular-nums">
                              <span>{formatDuration(item.durationSec)}</span>
                              <span className="mx-1.5" aria-hidden="true">·</span>
                              <span>{formatBytes(item.size)}</span>
                              <span className="mx-1.5" aria-hidden="true">·</span>
                              <span>{new Date(item.createdAt).toLocaleDateString()}</span>
                            </div>
                          </>
                        )}
                      </div>
                    </div>

                    <div className="flex items-center gap-1.5 shrink-0">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingId(item.id);
                          setEditName(item.name);
                        }}
                        aria-label={isBangla ? 'নাম বদলান' : 'Rename'}
                        className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer helper-press"
                      >
                        <Pencil className="w-4 h-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDownload(item)}
                        aria-label={isBangla ? 'ডাউনলোড' : 'Download'}
                        className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer helper-press"
                      >
                        <Download className="w-4 h-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDelete(item.id)}
                        aria-label={isBangla ? 'মুছে ফেলুন' : 'Delete'}
                        className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] text-rose-500 flex items-center justify-center cursor-pointer helper-press"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>

                  {isPlaying && playingUrl && (
                    <audio
                      ref={audioElRef}
                      src={playingUrl}
                      controls
                      autoPlay
                      onEnded={() => {
                        URL.revokeObjectURL(playingUrl);
                        setPlayingUrl(null);
                        setPlayingId(null);
                      }}
                      className="w-full h-10"
                    />
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
