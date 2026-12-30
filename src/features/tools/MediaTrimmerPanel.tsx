import React, { useRef, useState } from 'react';
import { Download, Scissors } from 'lucide-react';

interface MediaTrimmerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function encodeWavSlice(buffer: AudioBuffer, startSec: number, endSec: number): Blob {
  const sr = buffer.sampleRate;
  const s0 = Math.max(0, Math.floor(startSec * sr));
  const s1 = Math.min(buffer.length, Math.floor(endSec * sr));
  const len = Math.max(1, s1 - s0);
  const ch = Math.min(2, buffer.numberOfChannels);
  const dataSize = len * ch * 2;
  const ab = new ArrayBuffer(44 + dataSize);
  const view = new DataView(ab);
  const wStr = (off: number, s: string) => {
    for (let i = 0; i < s.length; i++) view.setUint8(off + i, s.charCodeAt(i));
  };
  wStr(0, 'RIFF');
  view.setUint32(4, 36 + dataSize, true);
  wStr(8, 'WAVE');
  wStr(12, 'fmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, ch, true);
  view.setUint32(24, sr, true);
  view.setUint32(28, sr * ch * 2, true);
  view.setUint16(32, ch * 2, true);
  view.setUint16(34, 16, true);
  wStr(36, 'data');
  view.setUint32(40, dataSize, true);

  const chans = Array.from({ length: ch }, (_, i) => buffer.getChannelData(i));
  let off = 44;
  for (let i = s0; i < s1; i++) {
    for (let c = 0; c < ch; c++) {
      const sample = Math.max(-1, Math.min(1, chans[c][i] || 0));
      view.setInt16(off, sample < 0 ? sample * 0x8000 : sample * 0x7fff, true);
      off += 2;
    }
  }
  return new Blob([ab], { type: 'audio/wav' });
}

export const MediaTrimmerPanel: React.FC<MediaTrimmerPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [fileName, setFileName] = useState('');
  const [audioBuffer, setAudioBuffer] = useState<AudioBuffer | null>(null);
  const [duration, setDuration] = useState(0);
  const [startSec, setStartSec] = useState(0);
  const [endSec, setEndSec] = useState(10);
  const [trimmedUrl, setTrimmedUrl] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setFileName(file.name);
    if (trimmedUrl) {
      URL.revokeObjectURL(trimmedUrl);
      setTrimmedUrl(null);
    }
    try {
      const ctx = new AudioContext();
      const buf = await ctx.decodeAudioData(await file.arrayBuffer());
      ctx.close().catch(() => undefined);
      setAudioBuffer(buf);
      setDuration(buf.duration);
      setStartSec(0);
      setEndSec(Math.min(buf.duration, Math.max(1, Math.round(buf.duration))));
    } catch {
      setError(
        isBangla
          ? 'ব্রাউজারে এই ফাইলটি খোলা যায়নি। Android অ্যাপে বিল্ট-ইন ffmpeg দিয়ে অডিও ও ভিডিও দুটোই কাটা যায়।'
          : 'Could not decode this file in browser. Use the Android APK for full audio/video ffmpeg trimming.'
      );
    } finally {
      e.target.value = '';
    }
  };

  const handleTrim = () => {
    if (!audioBuffer || endSec <= startSec) return;
    if (trimmedUrl) URL.revokeObjectURL(trimmedUrl);
    const wav = encodeWavSlice(audioBuffer, startSec, endSec);
    setTrimmedUrl(URL.createObjectURL(wav));
    onShowToast(isBangla ? 'ক্লিপ ট্রিম সম্পন্ন!' : 'Clip trimmed!');
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="audio/*,video/*"
        className="hidden"
        onChange={handleFile}
      />
      <button
        type="button"
        onClick={() => fileRef.current?.click()}
        className="w-full min-h-[56px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
      >
        <Scissors className="w-5 h-5" />
        <span>{fileName || (isBangla ? 'অডিও / ভিডিও বাছুন' : 'Choose Audio / Video')}</span>
      </button>

      {error && <p className="text-xs font-semibold text-amber-600 dark:text-amber-400">{error}</p>}

      {audioBuffer && (
        <div className="rounded-3xl app-card border p-5 space-y-4">
          <div className="text-xs app-muted tabular-nums">
            {isBangla ? 'মোট সময়' : 'Duration'}: {duration.toFixed(1)}s · {isBangla ? 'সিলেক্টেড' : 'Selected'}:{' '}
            {Math.max(0, endSec - startSec).toFixed(1)}s
          </div>

          <label className="block text-xs font-semibold space-y-1">
            <div className="flex justify-between tabular-nums">
              <span>{isBangla ? 'শুরু (সেকেন্ড)' : 'Start (sec)'}</span>
              <span>{startSec.toFixed(1)}s</span>
            </div>
            <input
              type="range"
              min={0}
              max={Math.max(0.5, duration - 0.5)}
              step={0.5}
              value={startSec}
              onChange={(e) => {
                const v = Number(e.target.value);
                setStartSec(v);
                if (v >= endSec) setEndSec(Math.min(duration, v + 0.5));
              }}
              className="w-full accent-[#147D83]"
            />
          </label>

          <label className="block text-xs font-semibold space-y-1">
            <div className="flex justify-between tabular-nums">
              <span>{isBangla ? 'শেষ (সেকেন্ড)' : 'End (sec)'}</span>
              <span>{endSec.toFixed(1)}s</span>
            </div>
            <input
              type="range"
              min={Math.min(duration, startSec + 0.5)}
              max={duration}
              step={0.5}
              value={endSec}
              onChange={(e) => setEndSec(Number(e.target.value))}
              className="w-full accent-[#147D83]"
            />
          </label>

          <button
            type="button"
            onClick={handleTrim}
            className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold cursor-pointer helper-press"
          >
            {isBangla ? 'ক্লিপ কাটুন' : 'Trim Selected Clip'}
          </button>

          {trimmedUrl && (
            <div className="space-y-3 pt-2">
              <audio src={trimmedUrl} controls className="w-full" />
              <a
                href={trimmedUrl}
                download={`trimmed-${fileName.replace(/\.[^.]+$/, '') || 'clip'}.wav`}
                className="w-full min-h-[44px] rounded-xl app-accent-soft text-xs font-bold flex items-center justify-center gap-2"
              >
                <Download className="w-4 h-4" />
                <span>{isBangla ? 'ডাউনলোড করুন' : 'Download Trimmed Clip'}</span>
              </a>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
