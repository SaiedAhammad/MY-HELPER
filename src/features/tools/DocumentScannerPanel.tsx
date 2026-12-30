import React, { useRef, useState } from 'react';
import {
  Camera,
  Download,
  FilePlus2,
  RotateCw,
  Trash2,
} from 'lucide-react';

interface ScannedPage {
  id: string;
  name: string;
  originalUrl: string;
  processedUrl: string;
  width: number;
  height: number;
}

type ScanFilter = 'magic' | 'bw' | 'gray' | 'original';

interface DocumentScannerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function dataUrlToBytes(dataUrl: string): Uint8Array {
  const b64 = dataUrl.split(',')[1] || '';
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function buildMultiPagePdf(pages: Array<{ jpeg: Uint8Array; w: number; h: number }>): Blob {
  const enc = new TextEncoder();
  const chunks: Uint8Array[] = [];
  const offsets: number[] = [0];
  let pos = 0;
  const pushStr = (s: string) => {
    const b = enc.encode(s);
    chunks.push(b);
    pos += b.length;
  };
  const pushBytes = (b: Uint8Array) => {
    chunks.push(b);
    pos += b.length;
  };

  pushStr('%PDF-1.4\n%\xFF\xFF\xFF\xFF\n');
  const pageIds = pages.map((_, i) => 3 + i * 3);
  offsets[1] = pos;
  pushStr('1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n');
  offsets[2] = pos;
  pushStr(`2 0 obj\n<< /Type /Pages /Kids [${pageIds.map((id) => `${id} 0 R`).join(' ')}] /Count ${pages.length} >>\nendobj\n`);

  const a4W = 595.28;
  const a4H = 841.89;
  pages.forEach((p, i) => {
    const ratio = Math.min(a4W / p.w, a4H / p.h);
    const drawW = p.w * ratio;
    const drawH = p.h * ratio;
    const drawX = (a4W - drawW) / 2;
    const drawY = (a4H - drawH) / 2;
    const pageId = 3 + i * 3;
    const contentId = 4 + i * 3;
    const imgId = 5 + i * 3;
    const stream = enc.encode(`q\n${drawW.toFixed(2)} 0 0 ${drawH.toFixed(2)} ${drawX.toFixed(2)} ${drawY.toFixed(2)} cm\n/Im${i} Do\nQ\n`);

    offsets[pageId] = pos;
    pushStr(`${pageId} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${a4W} ${a4H}] /Resources << /XObject << /Im${i} ${imgId} 0 R >> >> /Contents ${contentId} 0 R >>\nendobj\n`);
    offsets[contentId] = pos;
    pushStr(`${contentId} 0 obj\n<< /Length ${stream.length} >>\nstream\n`);
    pushBytes(stream);
    pushStr('\nendstream\nendobj\n');
    offsets[imgId] = pos;
    pushStr(`${imgId} 0 obj\n<< /Type /XObject /Subtype /Image /Width ${p.w} /Height ${p.h} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${p.jpeg.length} >>\nstream\n`);
    pushBytes(p.jpeg);
    pushStr('\nendstream\nendobj\n');
  });

  const xrefStart = pos;
  pushStr(`xref\n0 ${offsets.length}\n0000000000 65535 f \n`);
  for (let i = 1; i < offsets.length; i++) {
    pushStr(`${String(offsets[i]).padStart(10, '0')} 00000 n \n`);
  }
  pushStr(`trailer\n<< /Size ${offsets.length} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF`);
  const parts: BlobPart[] = chunks.map((c) => c.slice().buffer as ArrayBuffer);
  return new Blob(parts, { type: 'application/pdf' });
}

async function applyScanFilter(
  dataUrl: string,
  filter: ScanFilter,
  brightness: number,
  contrast: number,
  rotateDeg = 0
): Promise<{ url: string; width: number; height: number }> {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => {
      const swap = rotateDeg % 180 !== 0;
      const maxDim = 1600;
      const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
      const w = Math.max(1, Math.round((swap ? img.height : img.width) * scale));
      const h = Math.max(1, Math.round((swap ? img.width : img.height) * scale));
      const canvas = document.createElement('canvas');
      canvas.width = w;
      canvas.height = h;
      const ctx = canvas.getContext('2d');
      if (!ctx) {
        resolve({ url: dataUrl, width: img.width, height: img.height });
        return;
      }
      ctx.save();
      ctx.translate(w / 2, h / 2);
      ctx.rotate((rotateDeg * Math.PI) / 180);
      const dw = swap ? h : w;
      const dh = swap ? w : h;
      const bVal = 100 + brightness;
      const cVal = 100 + contrast;
      if (filter === 'magic') {
        ctx.filter = `brightness(${bVal + 12}%) contrast(${cVal + 32}%) saturate(118%)`;
      } else if (filter === 'bw') {
        ctx.filter = `grayscale(100%) brightness(${bVal + 16}%) contrast(${cVal + 120}%)`;
      } else if (filter === 'gray') {
        ctx.filter = `grayscale(100%) brightness(${bVal + 6}%) contrast(${cVal + 24}%)`;
      } else {
        ctx.filter = `brightness(${bVal}%) contrast(${cVal}%)`;
      }
      ctx.drawImage(img, -dw / 2, -dh / 2, dw, dh);
      ctx.restore();
      resolve({ url: canvas.toDataURL('image/jpeg', 0.88), width: w, height: h });
    };
    img.onerror = () => resolve({ url: dataUrl, width: 800, height: 1000 });
    img.src = dataUrl;
  });
}

export const DocumentScannerPanel: React.FC<DocumentScannerPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [pages, setPages] = useState<ScannedPage[]>([]);
  const [filter, setFilter] = useState<ScanFilter>('magic');
  const [brightness, setBrightness] = useState(5);
  const [contrast, setContrast] = useState(15);
  const [busy, setBusy] = useState(false);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const reprocessAll = async (nextFilter: ScanFilter, nextB: number, nextC: number) => {
    setFilter(nextFilter);
    setBrightness(nextB);
    setContrast(nextC);
    if (pages.length === 0) return;
    const updated = await Promise.all(
      pages.map(async (p) => {
        const res = await applyScanFilter(p.originalUrl, nextFilter, nextB, nextC, 0);
        return { ...p, processedUrl: res.url, width: res.width, height: res.height };
      })
    );
    setPages(updated);
  };

  const handleAddFiles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;
    setBusy(true);
    try {
      const added: ScannedPage[] = [];
      for (const file of Array.from(files)) {
        const originalUrl = await new Promise<string>((resolve) => {
          const r = new FileReader();
          r.onload = () => resolve(String(r.result || ''));
          r.readAsDataURL(file);
        });
        const res = await applyScanFilter(originalUrl, filter, brightness, contrast, 0);
        added.push({
          id: `scan_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
          name: file.name,
          originalUrl,
          processedUrl: res.url,
          width: res.width,
          height: res.height,
        });
      }
      setPages((prev) => [...prev, ...added]);
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  const handleRotate = async (id: string) => {
    const target = pages.find((p) => p.id === id);
    if (!target) return;
    const res = await applyScanFilter(target.processedUrl, 'original', 0, 0, 90);
    setPages((prev) =>
      prev.map((p) =>
        p.id === id ? { ...p, processedUrl: res.url, originalUrl: res.url, width: res.width, height: res.height } : p
      )
    );
  };

  const handleExportPdf = () => {
    if (pages.length === 0) return;
    const pdf = buildMultiPagePdf(
      pages.map((p) => ({ jpeg: dataUrlToBytes(p.processedUrl), w: p.width, h: p.height }))
    );
    const url = URL.createObjectURL(pdf);
    const a = document.createElement('a');
    a.href = url;
    a.download = `MyHelper-Scan-${Date.now()}.pdf`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
    onShowToast(isBangla ? 'স্ক্যান PDF তৈরি ও ডাউনলোড হয়েছে!' : 'Scanned PDF downloaded!');
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="image/*"
        capture="environment"
        multiple
        className="hidden"
        onChange={handleAddFiles}
      />

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <button
          type="button"
          onClick={() => fileRef.current?.click()}
          className="min-h-[56px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
        >
          <Camera className="w-5 h-5" />
          <span>{isBangla ? 'ক্যামেরা / ছবি স্ক্যান করুন' : 'Scan Photo / Camera'}</span>
        </button>
        <button
          type="button"
          disabled={pages.length === 0 || busy}
          onClick={handleExportPdf}
          className="min-h-[56px] rounded-2xl app-card border text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press disabled:opacity-50"
        >
          <Download className="w-5 h-5" />
          <span>
            {isBangla ? `PDF সেভ করুন (${pages.length})` : `Export PDF (${pages.length})`}
          </span>
        </button>
      </div>

      {/* Filters & sliders */}
      <div className="rounded-3xl app-card border p-4 space-y-4">
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
          {([
            ['magic', isBangla ? 'ম্যাজিক কালার' : 'Magic Color'],
            ['bw', isBangla ? 'সাদা-কালো (ডক)' : 'B&W Crisp'],
            ['gray', isBangla ? 'গ্রেস্কেল' : 'Grayscale'],
            ['original', isBangla ? 'অরিজিনাল' : 'Original'],
          ] as Array<[ScanFilter, string]>).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => reprocessAll(id, brightness, contrast)}
              className={`min-h-[40px] rounded-xl text-xs font-bold cursor-pointer transition-colors ${
                filter === id
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-surface-bg border border-[var(--app-border)] app-muted'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <label className="text-xs font-semibold space-y-1.5">
            <div className="flex justify-between">
              <span className="app-muted">{isBangla ? 'ব্রাইটনেস' : 'Brightness'}</span>
              <span className="tabular-nums">{brightness > 0 ? `+${brightness}` : brightness}</span>
            </div>
            <input
              type="range"
              min={-30}
              max={45}
              value={brightness}
              onChange={(e) => reprocessAll(filter, Number(e.target.value), contrast)}
              className="w-full accent-[#147D83]"
            />
          </label>
          <label className="text-xs font-semibold space-y-1.5">
            <div className="flex justify-between">
              <span className="app-muted">{isBangla ? 'কনট্রাস্ট' : 'Contrast'}</span>
              <span className="tabular-nums">{contrast > 0 ? `+${contrast}` : contrast}</span>
            </div>
            <input
              type="range"
              min={-20}
              max={60}
              value={contrast}
              onChange={(e) => reprocessAll(filter, brightness, Number(e.target.value))}
              className="w-full accent-[#147D83]"
            />
          </label>
        </div>
      </div>

      {pages.length === 0 ? (
        <div className="rounded-3xl app-card border p-10 text-center">
          <FilePlus2 className="w-9 h-9 mx-auto app-muted opacity-60 mb-2" />
          <div className="text-sm font-bold">
            {isBangla ? 'কোনো ডকুমেন্ট স্ক্যান করা হয়নি' : 'No scanned pages yet'}
          </div>
          <p className="mt-1 text-xs app-muted">
            {isBangla
              ? 'খাতা, আইডি কার্ড বা কাগজের ছবি তুলে সরাসরি ক্লিয়ার PDF বানান।'
              : 'Capture or upload ID cards, receipts, or notes to turn into crisp PDFs.'}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
          {pages.map((p, idx) => (
            <div key={p.id} className="rounded-2xl app-card border p-3 space-y-2.5">
              <div className="aspect-[3/4] rounded-xl overflow-hidden bg-slate-900/10 flex items-center justify-center">
                <img
                  src={p.processedUrl}
                  alt={p.name}
                  className="max-h-full max-w-full object-contain"
                />
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-bold tabular-nums">
                  {isBangla ? `পেজ ${idx + 1}` : `Page ${idx + 1}`}
                </span>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => handleRotate(p.id)}
                    aria-label="Rotate"
                    className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer"
                  >
                    <RotateCw className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => setPages((prev) => prev.filter((x) => x.id !== p.id))}
                    aria-label="Delete"
                    className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] text-rose-500 flex items-center justify-center cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
