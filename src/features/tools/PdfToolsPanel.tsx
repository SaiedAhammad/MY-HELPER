import React, { useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  Download,
  FilePlus2,
  FileStack,
  Image as ImageIcon,
  Minimize2,
  Trash2,
} from 'lucide-react';

interface SelectedImg {
  id: string;
  name: string;
  dataUrl: string;
  width: number;
  height: number;
}

type PdfTab = 'img2pdf' | 'merge' | 'compress';
type PageSize = 'a4' | 'letter' | 'fit';

function dataUrlToBytes(dataUrl: string): Uint8Array {
  const base64 = dataUrl.split(',')[1] || '';
  const bin = atob(base64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function concatUint8(arrays: Uint8Array[]): Uint8Array {
  const total = arrays.reduce((s, a) => s + a.length, 0);
  const out = new Uint8Array(total);
  let offset = 0;
  for (const a of arrays) {
    out.set(a, offset);
    offset += a.length;
  }
  return out;
}

// Pure zero-dependency PDF 1.4 builder that embeds real JPEG pages
function buildPdfFromJpegs(
  pages: Array<{ jpeg: Uint8Array; imgW: number; imgH: number; pageW: number; pageH: number; drawX: number; drawY: number; drawW: number; drawH: number }>
): Blob {
  const enc = new TextEncoder();
  const chunks: Uint8Array[] = [];
  const offsets: number[] = [0]; // obj 0 unused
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

  // Object numbering:
  // 1: Catalog
  // 2: Pages
  // For each page i (0..n-1):
  //   pageObj = 3 + i*3
  //   contentObj = 4 + i*3
  //   imgObj = 5 + i*3
  const pageIds = pages.map((_, i) => 3 + i * 3);

  offsets[1] = pos;
  pushStr('1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n');

  offsets[2] = pos;
  pushStr(`2 0 obj\n<< /Type /Pages /Kids [${pageIds.map((id) => `${id} 0 R`).join(' ')}] /Count ${pages.length} >>\nendobj\n`);

  pages.forEach((p, i) => {
    const pageId = 3 + i * 3;
    const contentId = 4 + i * 3;
    const imgId = 5 + i * 3;
    const stream = `q\n${p.drawW.toFixed(2)} 0 0 ${p.drawH.toFixed(2)} ${p.drawX.toFixed(2)} ${p.drawY.toFixed(2)} cm\n/Im${i} Do\nQ\n`;
    const streamBytes = enc.encode(stream);

    offsets[pageId] = pos;
    pushStr(
      `${pageId} 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${p.pageW.toFixed(2)} ${p.pageH.toFixed(2)}] /Resources << /XObject << /Im${i} ${imgId} 0 R >> >> /Contents ${contentId} 0 R >>\nendobj\n`
    );

    offsets[contentId] = pos;
    pushStr(`${contentId} 0 obj\n<< /Length ${streamBytes.length} >>\nstream\n`);
    pushBytes(streamBytes);
    pushStr('\nendstream\nendobj\n');

    offsets[imgId] = pos;
    pushStr(
      `${imgId} 0 obj\n<< /Type /XObject /Subtype /Image /Width ${p.imgW} /Height ${p.imgH} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${p.jpeg.length} >>\nstream\n`
    );
    pushBytes(p.jpeg);
    pushStr('\nendstream\nendobj\n');
  });

  const xrefStart = pos;
  const count = offsets.length;
  pushStr(`xref\n0 ${count}\n`);
  pushStr('0000000000 65535 f \n');
  for (let i = 1; i < count; i++) {
    pushStr(`${String(offsets[i]).padStart(10, '0')} 00000 n \n`);
  }
  pushStr(`trailer\n<< /Size ${count} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF`);

  const finalBytes = concatUint8(chunks);
  return new Blob([finalBytes.buffer as ArrayBuffer], { type: 'application/pdf' });
}

async function imageToJpegPage(
  dataUrl: string,
  pageSize: PageSize,
  quality: number
) {
  return new Promise<{
    jpeg: Uint8Array;
    imgW: number;
    imgH: number;
    pageW: number;
    pageH: number;
    drawX: number;
    drawY: number;
    drawW: number;
    drawH: number;
  }>((resolve, reject) => {
    const img = new Image();
    img.onload = () => {
      const maxDim = quality < 0.55 ? 1200 : quality < 0.8 ? 1600 : 2200;
      let w = img.naturalWidth;
      let h = img.naturalHeight;
      if (w > maxDim || h > maxDim) {
        const s = maxDim / Math.max(w, h);
        w = Math.round(w * s);
        h = Math.round(h * s);
      }
      const canvas = document.createElement('canvas');
      canvas.width = w;
      canvas.height = h;
      const ctx = canvas.getContext('2d');
      if (!ctx) return reject(new Error('Canvas unavailable'));
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, w, h);
      ctx.drawImage(img, 0, 0, w, h);
      const jpegUrl = canvas.toDataURL('image/jpeg', quality);
      const jpeg = dataUrlToBytes(jpegUrl);

      let pageW = 595.28; // A4 pt
      let pageH = 841.89;
      if (pageSize === 'letter') {
        pageW = 612;
        pageH = 792;
      } else if (pageSize === 'fit') {
        pageW = w;
        pageH = h;
      }
      const margin = pageSize === 'fit' ? 0 : 24;
      const availW = pageW - margin * 2;
      const availH = pageH - margin * 2;
      const scale = Math.min(availW / w, availH / h);
      const drawW = w * scale;
      const drawH = h * scale;
      const drawX = (pageW - drawW) / 2;
      const drawY = (pageH - drawH) / 2;

      resolve({ jpeg, imgW: w, imgH: h, pageW, pageH, drawX, drawY, drawW, drawH });
    };
    img.onerror = () => reject(new Error('Could not decode image'));
    img.src = dataUrl;
  });
}

interface PdfToolsPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const PdfToolsPanel: React.FC<PdfToolsPanelProps> = ({ isBangla, onShowToast }) => {
  const [tab, setTab] = useState<PdfTab>('img2pdf');
  const [images, setImages] = useState<SelectedImg[]>([]);
  const [pageSize, setPageSize] = useState<PageSize>('a4');
  const [quality, setQuality] = useState(0.78);
  const [busy, setBusy] = useState(false);
  const [lastPdf, setLastPdf] = useState<{ url: string; name: string; sizeKb: number } | null>(null);

  const handleAddImages = async (files: FileList | null) => {
    if (!files?.length) return;
    const added: SelectedImg[] = [];
    for (const file of Array.from(files)) {
      if (!file.type.startsWith('image/')) continue;
      const dataUrl = await new Promise<string>((res) => {
        const reader = new FileReader();
        reader.onload = () => res(String(reader.result || ''));
        reader.readAsDataURL(file);
      });
      const dims = await new Promise<{ w: number; h: number }>((res) => {
        const img = new Image();
        img.onload = () => res({ w: img.naturalWidth, h: img.naturalHeight });
        img.onerror = () => res({ w: 800, h: 600 });
        img.src = dataUrl;
      });
      added.push({
        id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        name: file.name,
        dataUrl,
        width: dims.w,
        height: dims.h,
      });
    }
    setImages((prev) => [...prev, ...added]);
    setLastPdf(null);
  };

  const moveItem = (idx: number, dir: -1 | 1) => {
    setImages((prev) => {
      const next = [...prev];
      const target = idx + dir;
      if (target < 0 || target >= next.length) return prev;
      [next[idx], next[target]] = [next[target], next[idx]];
      return next;
    });
  };

  const handleGeneratePdf = async () => {
    if (!images.length) return;
    setBusy(true);
    try {
      const pages = [];
      for (const img of images) {
        pages.push(await imageToJpegPage(img.dataUrl, pageSize, quality));
      }
      const blob = buildPdfFromJpegs(pages);
      if (lastPdf) URL.revokeObjectURL(lastPdf.url);
      const url = URL.createObjectURL(blob);
      const name = `MyHelper_${new Date().toISOString().slice(0, 10)}.pdf`;
      setLastPdf({ url, name, sizeKb: Math.max(1, Math.round(blob.size / 1024)) });
      onShowToast(isBangla ? 'PDF তৈরি হয়েছে!' : 'PDF created!');
    } catch {
      onShowToast(isBangla ? 'PDF তৈরি করা যায়নি' : 'Failed to create PDF');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-3 gap-2 p-1 rounded-2xl app-card border">
        {[
          { id: 'img2pdf' as const, label: isBangla ? 'ছবি → PDF' : 'Image → PDF', icon: ImageIcon },
          { id: 'merge' as const, label: isBangla ? 'মার্জ' : 'Merge', icon: FileStack },
          { id: 'compress' as const, label: isBangla ? 'কমপ্রেস' : 'Compress', icon: Minimize2 },
        ].map((item) => {
          const Icon = item.icon;
          const active = tab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={`min-h-[42px] px-2 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 cursor-pointer transition ${
                active ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black' : 'app-muted'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{item.label}</span>
            </button>
          );
        })}
      </div>

      {tab === 'img2pdf' && (
        <div className="rounded-3xl app-card border p-4 space-y-4 soft-3d-card">
          <label className="w-full min-h-[96px] rounded-2xl border border-dashed border-[var(--app-border)] flex flex-col items-center justify-center gap-1.5 cursor-pointer hover:border-[#147D83]/60 transition">
            <FilePlus2 className="w-6 h-6 app-accent-text" />
            <span className="text-sm font-bold">
              {isBangla ? 'ছবি নির্বাচন করুন (একাধিক)' : 'Select images (multiple)'}
            </span>
            <span className="text-[11px] app-muted">JPG, PNG, WebP</span>
            <input
              type="file"
              accept="image/*"
              multiple
              className="hidden"
              onChange={(e) => handleAddImages(e.target.files)}
            />
          </label>

          {images.length > 0 && (
            <>
              <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
                {images.map((img, idx) => (
                  <div
                    key={img.id}
                    className="flex items-center gap-3 p-2 rounded-2xl app-surface-bg border border-[var(--app-border)]"
                  >
                    <img
                      src={img.dataUrl}
                      alt={img.name}
                      className="w-11 h-11 rounded-xl object-cover shrink-0"
                    />
                    <div className="min-w-0 flex-1">
                      <div className="text-xs font-bold truncate">{img.name}</div>
                      <div className="text-[11px] app-muted tabular-nums">
                        {img.width} × {img.height}
                      </div>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => moveItem(idx, -1)}
                        className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-black/10 dark:hover:bg-white/10 cursor-pointer"
                      >
                        <ArrowUp className="w-4 h-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => moveItem(idx, 1)}
                        className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-black/10 dark:hover:bg-white/10 cursor-pointer"
                      >
                        <ArrowDown className="w-4 h-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setImages((p) => p.filter((x) => x.id !== img.id))}
                        className="w-8 h-8 rounded-lg flex items-center justify-center text-rose-500 hover:bg-rose-500/10 cursor-pointer"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>

              <div className="grid grid-cols-3 gap-2">
                {(['a4', 'letter', 'fit'] as PageSize[]).map((ps) => (
                  <button
                    key={ps}
                    type="button"
                    onClick={() => setPageSize(ps)}
                    className={`min-h-[38px] rounded-xl text-xs font-bold border cursor-pointer ${
                      pageSize === ps
                        ? 'bg-[#147D83]/15 border-[#147D83] text-[#147D83] dark:text-[#7FF0E8]'
                        : 'border-[var(--app-border)] app-muted'
                    }`}
                  >
                    {ps === 'a4' ? 'A4' : ps === 'letter' ? 'Letter' : isBangla ? 'ছবির সাইজ' : 'Fit Image'}
                  </button>
                ))}
              </div>

              <div className="space-y-1">
                <div className="flex justify-between text-xs font-semibold">
                  <span>{isBangla ? 'কোয়ালিটি / সাইজ' : 'Quality / Compression'}</span>
                  <span className="tabular-nums">{Math.round(quality * 100)}%</span>
                </div>
                <input
                  type="range"
                  min={0.35}
                  max={0.95}
                  step={0.05}
                  value={quality}
                  onChange={(e) => setQuality(Number(e.target.value))}
                  className="w-full accent-[#147D83]"
                />
              </div>

              <button
                type="button"
                disabled={busy}
                onClick={handleGeneratePdf}
                className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-extrabold flex items-center justify-center gap-2 cursor-pointer helper-press"
              >
                {busy
                  ? isBangla
                    ? 'তৈরি হচ্ছে…'
                    : 'Creating PDF…'
                  : isBangla
                    ? `${images.length}টি ছবি দিয়ে PDF তৈরি করুন`
                    : `Create PDF (${images.length} pages)`}
              </button>
            </>
          )}

          {lastPdf && (
            <div className="flex items-center justify-between gap-3 p-3 rounded-2xl bg-emerald-500/10 border border-emerald-500/30">
              <div className="min-w-0">
                <div className="text-xs font-bold truncate">{lastPdf.name}</div>
                <div className="text-[11px] text-emerald-600 dark:text-emerald-400 tabular-nums">
                  {lastPdf.sizeKb} KB · {images.length} pages
                </div>
              </div>
              <a
                href={lastPdf.url}
                download={lastPdf.name}
                className="min-h-[38px] px-3.5 rounded-xl bg-emerald-600 text-white text-xs font-bold inline-flex items-center gap-1.5 shrink-0"
              >
                <Download className="w-4 h-4" />
                {isBangla ? 'ডাউনলোড' : 'Save'}
              </a>
            </div>
          )}
        </div>
      )}

      {(tab === 'merge' || tab === 'compress') && (
        <div className="rounded-3xl app-card border p-5 space-y-3 text-center soft-3d-card">
          <div className="w-14 h-14 mx-auto rounded-2xl bg-[#147D83]/15 flex items-center justify-center">
            {tab === 'merge' ? (
              <FileStack className="w-7 h-7 app-accent-text" />
            ) : (
              <Minimize2 className="w-7 h-7 app-accent-text" />
            )}
          </div>
          <h3 className="text-base font-extrabold">
            {tab === 'merge'
              ? isBangla
                ? 'একাধিক PDF মার্জ (Android অ্যাপে)'
                : 'Merge PDFs (Native in Android APK)'
              : isBangla
                ? 'PDF কমপ্রেস (Android অ্যাপে)'
                : 'Compress PDF (Native in Android APK)'}
          </h3>
          <p className="text-xs app-muted max-w-sm mx-auto leading-relaxed">
            {isBangla
              ? 'সম্পূর্ণ অফলাইন PDF মার্জ ও পেজ কমপ্রেশন আপনার Android APK-তে নেটিভ PdfRenderer ও PdfDocument ইঞ্জিন দিয়ে সরাসরি কাজ করে। ওয়েবে এখন "ছবি → PDF" ট্যাব থেকে কমপ্রেসড PDF তৈরি করতে পারবেন।'
              : 'Full offline PDF merging and page-level compression run natively inside the Android APK using PdfRenderer & PdfDocument. On Web, use "Image → PDF" with the quality slider for compressed PDFs.'}
          </p>
        </div>
      )}
    </div>
  );
};
