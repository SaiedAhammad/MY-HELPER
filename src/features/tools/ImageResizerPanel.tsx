import React, { useCallback, useEffect, useState } from 'react';
import { Download, Image as ImageIcon, Lock, Unlock } from 'lucide-react';

interface ImageResizerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

type OutFormat = 'image/jpeg' | 'image/webp' | 'image/png';

function formatKb(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export const ImageResizerPanel: React.FC<ImageResizerPanelProps> = ({ isBangla, onShowToast }) => {
  const [srcUrl, setSrcUrl] = useState<string | null>(null);
  const [srcName, setSrcName] = useState('image');
  const [origW, setOrigW] = useState(0);
  const [origH, setOrigH] = useState(0);
  const [origSize, setOrigSize] = useState(0);

  const [targetW, setTargetW] = useState(1280);
  const [targetH, setTargetH] = useState(720);
  const [lockRatio, setLockRatio] = useState(true);
  const [quality, setQuality] = useState(0.8);
  const [format, setFormat] = useState<OutFormat>('image/jpeg');

  const [outUrl, setOutUrl] = useState<string | null>(null);
  const [outSize, setOutSize] = useState(0);

  const handleFile = (file?: File) => {
    if (!file || !file.type.startsWith('image/')) return;
    if (srcUrl) URL.revokeObjectURL(srcUrl);
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      setSrcUrl(url);
      setSrcName(file.name.replace(/\.[^.]+$/, '') || 'image');
      setOrigW(img.naturalWidth);
      setOrigH(img.naturalHeight);
      setOrigSize(file.size);
      setTargetW(img.naturalWidth);
      setTargetH(img.naturalHeight);
    };
    img.src = url;
  };

  const renderPreview = useCallback(() => {
    if (!srcUrl || targetW < 10 || targetH < 10) return;
    const img = new Image();
    img.onload = () => {
      const canvas = document.createElement('canvas');
      canvas.width = targetW;
      canvas.height = targetH;
      const ctx = canvas.getContext('2d');
      if (!ctx) return;
      if (format === 'image/jpeg') {
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(0, 0, targetW, targetH);
      }
      ctx.drawImage(img, 0, 0, targetW, targetH);
      canvas.toBlob(
        (blob) => {
          if (!blob) return;
          setOutUrl((prev) => {
            if (prev) URL.revokeObjectURL(prev);
            return URL.createObjectURL(blob);
          });
          setOutSize(blob.size);
        },
        format,
        format === 'image/png' ? undefined : quality
      );
    };
    img.src = srcUrl;
  }, [srcUrl, targetW, targetH, quality, format]);

  useEffect(() => {
    const t = window.setTimeout(renderPreview, 120);
    return () => window.clearTimeout(t);
  }, [renderPreview]);

  const applyScalePreset = (pct: number) => {
    if (!origW || !origH) return;
    setTargetW(Math.max(16, Math.round((origW * pct) / 100)));
    setTargetH(Math.max(16, Math.round((origH * pct) / 100)));
  };

  const ext = format === 'image/png' ? 'png' : format === 'image/webp' ? 'webp' : 'jpg';
  const savedPct = origSize > 0 && outSize > 0 ? Math.round(((origSize - outSize) / origSize) * 100) : 0;

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-4 space-y-4 soft-3d-card">
        <label className="w-full min-h-[104px] rounded-2xl border border-dashed border-[var(--app-border)] flex flex-col items-center justify-center gap-1.5 cursor-pointer hover:border-[#147D83]/60 transition">
          <ImageIcon className="w-6 h-6 app-accent-text" />
          <span className="text-sm font-bold">
            {isBangla ? 'রিসাইজ/কমপ্রেস করার ছবি বাছুন' : 'Choose an image to resize or compress'}
          </span>
          <span className="text-[11px] app-muted">JPG, PNG, WebP</span>
          <input
            type="file"
            accept="image/*"
            className="hidden"
            onChange={(e) => handleFile(e.target.files?.[0])}
          />
        </label>

        {srcUrl && (
          <>
            {outUrl && (
              <div className="rounded-2xl overflow-hidden bg-black/10 dark:bg-white/5 border border-[var(--app-border)] flex flex-col items-center p-2 gap-2">
                <img
                  src={outUrl}
                  alt="Preview"
                  className="max-h-52 rounded-xl object-contain"
                />
                <div className="flex items-center gap-3 text-[11px] font-bold tabular-nums">
                  <span className="app-muted">
                    {origW}×{origH} · {formatKb(origSize)}
                  </span>
                  <span>→</span>
                  <span className="text-emerald-600 dark:text-emerald-400">
                    {targetW}×{targetH} · {formatKb(outSize)}
                    {savedPct > 0 ? ` (-${savedPct}%)` : ''}
                  </span>
                </div>
              </div>
            )}

            <div className="flex items-center gap-2">
              <div className="flex-1">
                <label className="text-[11px] app-muted font-semibold">Width (px)</label>
                <input
                  type="number"
                  value={targetW}
                  min={16}
                  max={8000}
                  onChange={(e) => {
                    const w = Math.max(16, Number(e.target.value) || 16);
                    setTargetW(w);
                    if (lockRatio && origW > 0) setTargetH(Math.max(16, Math.round((w * origH) / origW)));
                  }}
                  className="w-full mt-1 rounded-xl app-surface-bg border border-[var(--app-border)] px-3 py-2 text-sm font-bold tabular-nums"
                />
              </div>
              <button
                type="button"
                onClick={() => setLockRatio((v) => !v)}
                aria-label="Lock aspect ratio"
                className="mt-5 w-10 h-10 rounded-xl border border-[var(--app-border)] flex items-center justify-center cursor-pointer"
              >
                {lockRatio ? <Lock className="w-4 h-4 app-accent-text" /> : <Unlock className="w-4 h-4 app-muted" />}
              </button>
              <div className="flex-1">
                <label className="text-[11px] app-muted font-semibold">Height (px)</label>
                <input
                  type="number"
                  value={targetH}
                  min={16}
                  max={8000}
                  onChange={(e) => {
                    const h = Math.max(16, Number(e.target.value) || 16);
                    setTargetH(h);
                    if (lockRatio && origH > 0) setTargetW(Math.max(16, Math.round((h * origW) / origH)));
                  }}
                  className="w-full mt-1 rounded-xl app-surface-bg border border-[var(--app-border)] px-3 py-2 text-sm font-bold tabular-nums"
                />
              </div>
            </div>

            <div className="grid grid-cols-4 gap-2">
              {[25, 50, 75, 100].map((pct) => (
                <button
                  key={pct}
                  type="button"
                  onClick={() => applyScalePreset(pct)}
                  className="min-h-[36px] rounded-xl border border-[var(--app-border)] text-xs font-bold hover:border-[#147D83] cursor-pointer tabular-nums"
                >
                  {pct}%
                </button>
              ))}
            </div>

            <div className="grid grid-cols-3 gap-2">
              {[
                { id: 'image/jpeg' as OutFormat, label: 'JPG' },
                { id: 'image/webp' as OutFormat, label: 'WebP' },
                { id: 'image/png' as OutFormat, label: 'PNG' },
              ].map((f) => (
                <button
                  key={f.id}
                  type="button"
                  onClick={() => setFormat(f.id)}
                  className={`min-h-[38px] rounded-xl text-xs font-bold border cursor-pointer ${
                    format === f.id
                      ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black border-transparent'
                      : 'border-[var(--app-border)] app-muted'
                  }`}
                >
                  {f.label}
                </button>
              ))}
            </div>

            {format !== 'image/png' && (
              <div className="space-y-1">
                <div className="flex justify-between text-xs font-semibold">
                  <span>{isBangla ? 'কোয়ালিটি' : 'Compression Quality'}</span>
                  <span className="tabular-nums">{Math.round(quality * 100)}%</span>
                </div>
                <input
                  type="range"
                  min={0.15}
                  max={1}
                  step={0.05}
                  value={quality}
                  onChange={(e) => setQuality(Number(e.target.value))}
                  className="w-full accent-[#147D83]"
                />
              </div>
            )}

            {outUrl && (
              <a
                href={outUrl}
                download={`${srcName}_resized.${ext}`}
                onClick={() => onShowToast(isBangla ? 'ছবি সেভ হচ্ছে!' : 'Saving image!')}
                className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-extrabold flex items-center justify-center gap-2 helper-press"
              >
                <Download className="w-4 h-4" />
                <span>{isBangla ? `সেভ করুন (${formatKb(outSize)})` : `Download (${formatKb(outSize)})`}</span>
              </a>
            )}
          </>
        )}
      </div>
    </div>
  );
};
