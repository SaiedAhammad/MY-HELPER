import React, { useRef, useState } from 'react';
import { Download, Film, Music } from 'lucide-react';

interface VideoToAudioPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function audioBufferToWav(buffer: AudioBuffer, startSample = 0, endSample = buffer.length): Blob {
  const numCh = Math.min(2, buffer.numberOfChannels);
  const sampleRate = buffer.sampleRate;
  const length = Math.max(1, endSample - startSample);
  const dataSize = length * numCh * 2;
  const ab = new ArrayBuffer(44 + dataSize);
  const view = new DataView(ab);

  const writeStr = (off: number, str: string) => {
    for (let i = 0; i < str.length; i++) view.setUint8(off + i, str.charCodeAt(i));
  };

  writeStr(0, 'RIFF');
  view.setUint32(4, 36 + dataSize, true);
  writeStr(8, 'WAVE');
  writeStr(12, 'fmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, numCh, true);
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * numCh * 2, true);
  view.setUint16(32, numCh * 2, true);
  view.setUint16(34, 16, true);
  writeStr(36, 'data');
  view.setUint32(40, dataSize, true);

  const channels = Array.from({ length: numCh }, (_, c) => buffer.getChannelData(c));
  let offset = 44;
  for (let i = startSample; i < endSample; i++) {
    for (let c = 0; c < numCh; c++) {
      const sample = Math.max(-1, Math.min(1, channels[c][i] || 0));
      view.setInt16(offset, sample < 0 ? sample * 0x8000 : sample * 0x7fff, true);
      offset += 2;
    }
  }
  return new Blob([ab], { type: 'audio/wav' });
}

export const VideoToAudioPanel: React.FC<VideoToAudioPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [videoName, setVideoName] = useState('');
  const [audioUrl, setAudioUrl] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const handleConvert = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setBusy(true);
    setVideoName(file.name);
    if (audioUrl) {
      URL.revokeObjectURL(audioUrl);
      setAudioUrl(null);
    }
    try {
      const buf = await file.arrayBuffer();
      const ctx = new AudioContext();
      const decoded = await ctx.decodeAudioData(buf);
      const wavBlob = audioBufferToWav(decoded);
      ctx.close().catch(() => undefined);
      setAudioUrl(URL.createObjectURL(wavBlob));
      onShowToast(isBangla ? 'অডিও বের করা সম্পন্ন হয়েছে!' : 'Audio extracted successfully!');
    } catch {
      setError(
        isBangla
          ? 'এই ভিডিও কোডেক ব্রাউজারে ডিকোড হয়নি — Android APK-র বিল্ট-ইন ffmpeg দিয়ে যেকোনো ভিডিও সরাসরি MP3 করা যাবে।'
          : 'This codec is unsupported in browser decode. Use the Android APK (built-in ffmpeg) for universal MP3 extraction.'
      );
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="video/*"
        className="hidden"
        onChange={handleConvert}
      />
      <button
        type="button"
        onClick={() => fileRef.current?.click()}
        disabled={busy}
        className="w-full rounded-3xl app-card border border-dashed p-8 flex flex-col items-center gap-2 cursor-pointer helper-press"
      >
        <div className="w-12 h-12 rounded-2xl app-accent-soft flex items-center justify-center">
          <Film className="w-6 h-6" />
        </div>
        <div className="text-sm font-extrabold">
          {busy
            ? isBangla
              ? 'অডিও বের করা হচ্ছে...'
              : 'Extracting audio...'
            : videoName || (isBangla ? 'ভিডিও ফাইল বাছাই করুন' : 'Choose a Video File')}
        </div>
        <div className="text-xs app-muted">
          {isBangla
            ? 'ওয়েবে WAV ও Android APK-তে সরাসরি MP3 হিসেবে সেভ হবে'
            : 'Exports WAV on Web and MP3 via built-in ffmpeg on Android'}
        </div>
      </button>

      {error && <p className="text-xs font-semibold text-amber-600 dark:text-amber-400">{error}</p>}

      {audioUrl && (
        <div className="rounded-3xl app-card border p-5 space-y-4">
          <div className="flex items-center gap-2 text-sm font-extrabold">
            <Music className="w-4 h-4 app-accent-text" />
            <span className="truncate">{videoName.replace(/\.[^.]+$/, '')}.wav</span>
          </div>
          <audio src={audioUrl} controls className="w-full" />
          <a
            href={audioUrl}
            download={`${videoName.replace(/\.[^.]+$/, '') || 'audio'}.wav`}
            className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-2"
          >
            <Download className="w-4 h-4" />
            <span>{isBangla ? 'অডিও ডাউনলোড করুন' : 'Download Audio'}</span>
          </a>
        </div>
      )}
    </div>
  );
};
