import React, { useEffect, useRef, useState } from 'react';
import { Download, Image as ImageIcon } from 'lucide-react';

interface PassportPhotoPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

const PRESETS = [
  { id: 'passport', label: 'Passport (35×45mm)', w: 413, h: 531 },
  { id: 'us_visa', label: 'US Visa (2×2 in)', w: 600, h: 600 },
  { id: 'stamp', label: 'Stamp (20×25mm)', w: 236, h: 295 },
] as const;

const BG_COLORS = [
  { id: '#ffffff', label: 'White' },
  { id: '#1d4ed8', label: 'Passport Blue' },
  { id: '#60a5fa', label: 'Sky Blue' },
  { id: '#e5e7eb', label: 'Light Gray' },
  { id: '#dc2626', label: 'Red' },
];

export const PassportPhotoPanel: React.FC<PassportPhotoPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [srcUrl, setSrcUrl] = useState<string | null>(null);
  const [presetId, setPresetId] = useState<string>('passport');
  const [bgColor, setBgColor] = useState('#1d4ed8');
  const [removeBg, setRemoveBg] = useState(true);
  const [tolerance, setTolerance] = useState(42);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const activePreset = PRESETS.find((p) => p.id === presetId) || PRESETS[0];

  useEffect(() => {
    if (!srcUrl || !canvasRef.current) return;
    const canvas = canvasRef.current;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const img = new Image();
    img.onload = () => {
      canvas.width = activePreset.w;
      canvas.height = activePreset.h;
      ctx.fillStyle = bgColor;
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      // Center-crop cover draw
      const scale = Math.max(canvas.width / img.width, canvas.height / img.height);
      const dw = img.width * scale;
      const dh = img.height * scale;
      const dx = (canvas.width - dw) / 2;
      const dy = (canvas.height - dh) * 0.25;

      if (removeBg) {
        const off = document.createElement('canvas');
        off.width = canvas.width;
        off.height = canvas.height;
        const octx = off.getContext('2d');
        if (octx) {
          octx.drawImage(img, dx, dy, dw, dh);
          const idata = octx.getImageData(0, 0, off.width, off.height);
          const d = idata.data;
          // Sample top-left & top-right corner as background reference
          const r0 = Math.round((d[0] + d[(off.width - 1) * 4]) / 2);
          const g0 = Math.round((d[1] + d[(off.width - 1) * 4 + 1]) / 2);
          const b0 = Math.round((d[2] + d[(off.width - 1) * 4 + 2]) / 2);
          const thr = tolerance * tolerance * 3;
          for (let i = 0; i < d.length; i += 4) {
            const dr = d[i] - r0;
            const dg = d[i + 1] - g0;
            const db = d[i + 2] - b0;
            if (dr * dr + dg * dg + db * db < thr) {
              d[i + 3] = 0;
            }
          }
          octx.putImageData(idata, 0, 0);
          ctx.drawImage(off, 0, 0);
          return;
        }
      }
      ctx.drawImage(img, dx, dy, dw, dh);
    };
    img.src = srcUrl;
  }, [activePreset.h, activePreset.w, bgColor, removeBg, srcUrl, tolerance]);

  const downloadSingle = () => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const url = canvas.toDataURL('image/jpeg', 0.95);
    const a = document.createElement('a');
    a.href = url;
    a.download = `passport-${presetId}.jpg`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    onShowToast(isBangla ? 'পাসপোর্ট ছবি ডাউনলোড হয়েছে!' : 'Passport photo saved!');
  };

  const downloadSheet = () => {
    const src = canvasRef.current;
    if (!src) return;
    const sheet = document.createElement('canvas');
    sheet.width = 1240;
    sheet.height = 1754;
    const ctx = sheet.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, sheet.width, sheet.height);
    const cols = 3;
    const rows = 3;
    const gap = 36;
    const cellW = Math.min(350, Math.floor((sheet.width - gap * (cols + 1)) / cols));
    const cellH = Math.round((cellW * src.height) / src.width);
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        ctx.drawImage(src, gap + c * (cellW + gap), gap + r * (cellH + gap), cellW, cellH);
      }
    }
    const url = sheet.toDataURL('image/jpeg', 0.95);
    const a = document.createElement('a');
    a.href = url;
    a.download = `passport-sheet-9x.jpg`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    onShowToast(isBangla ? 'A4 প্রিন্ট শিট তৈরি হয়েছে!' : '9-copy A4 sheet saved!');
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (!f) return;
          if (srcUrl) URL.revokeObjectURL(srcUrl);
          setSrcUrl(URL.createObjectURL(f));
          e.target.value = '';
        }}
      />
      <button
        type="button"
        onClick={() => fileRef.current?.click()}
        className="w-full min-h-[54px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
      >
        <ImageIcon className="w-5 h-5" />
        <span>{isBangla ? 'পোর্ট্রেট ছবি বাছাই করুন' : 'Pick a Portrait Photo'}</span>
      </button>

      <div className="rounded-3xl app-card border p-5 space-y-4">
        <div className="flex flex-wrap gap-2">
          {PRESETS.map((p) => (
            <button
              key={p.id}
              type="button"
              onClick={() => setPresetId(p.id)}
              className={`min-h-[38px] px-3 rounded-xl text-xs font-bold cursor-pointer ${
                presetId === p.id
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-surface-bg border border-[var(--app-border)] app-muted'
              }`}
            >
              {p.label}
            </button>
          ))}
        </div>

        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-bold">
            {isBangla ? 'ব্যাকগ্রাউন্ড রিমুভ ও রং' : 'Remove Background & Color'}
          </span>
          <button
            type="button"
            onClick={() => setRemoveBg((v) => !v)}
            className={`min-h-[34px] px-3 rounded-xl text-xs font-bold cursor-pointer ${
              removeBg
                ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                : 'app-surface-bg border border-[var(--app-border)] app-muted'
            }`}
          >
            {removeBg ? (isBangla ? 'চালু' : 'ON') : isBangla ? 'বন্ধ' : 'OFF'}
          </button>
        </div>

        <div className="flex items-center gap-2.5 flex-wrap">
          {BG_COLORS.map((c) => (
            <button
              key={c.id}
              type="button"
              onClick={() => setBgColor(c.id)}
              title={c.label}
              className={`w-10 h-10 rounded-full border-2 cursor-pointer ${
                bgColor === c.id ? 'border-[#147D83] dark:border-[#7FF0E8] scale-110' : 'border-slate-300'
              }`}
              style={{ backgroundColor: c.id }}
            />
          ))}
        </div>

        {removeBg && (
          <label className="block text-xs font-semibold space-y-1">
            <div className="flex justify-between tabular-nums">
              <span className="app-muted">{isBangla ? 'ব্যাকগ্রাউন্ড সেনসিটিভিটি' : 'BG Tolerance'}</span>
              <span>{tolerance}</span>
            </div>
            <input
              type="range"
              min={15}
              max={95}
              value={tolerance}
              onChange={(e) => setTolerance(Number(e.target.value))}
              className="w-full accent-[#147D83]"
            />
          </label>
        )}

        {srcUrl && (
          <div className="flex flex-col items-center gap-4 pt-2">
            <canvas
              ref={canvasRef}
              className="max-h-72 rounded-xl border border-[var(--app-border)] shadow-md"
            />
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 w-full">
              <button
                type="button"
                onClick={downloadSingle}
                className="min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-2 cursor-pointer"
              >
                <Download className="w-4 h-4" />
                <span>{isBangla ? '১ কপি ডাউনলোড' : 'Save Single Photo'}</span>
              </button>
              <button
                type="button"
                onClick={downloadSheet}
                className="min-h-[46px] rounded-2xl app-surface-bg border border-[var(--app-border)] text-xs font-bold flex items-center justify-center gap-2 cursor-pointer"
              >
                <Download className="w-4 h-4" />
                <span>{isBangla ? '৯ কপি A4 শিট' : 'Save 9-Copy A4 Sheet'}</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
