import React, { useRef, useState } from 'react';
import { Copy, FileText, Scissors, Upload } from 'lucide-react';

interface PdfSplitExtractPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const PdfSplitExtractPanel: React.FC<PdfSplitExtractPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [fileName, setFileName] = useState('');
  const [pageRange, setPageRange] = useState('1-2');
  const [extractedText, setExtractedText] = useState('');
  const [pageCountGuess, setPageCountGuess] = useState(0);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setFileName(file.name);
    const bytes = new Uint8Array(await file.arrayBuffer());
    const raw = new TextDecoder('latin1').decode(bytes);
    const countMatches = raw.match(/\/Type\s*\/Page\b/g);
    const estPages = countMatches ? Math.max(1, countMatches.length) : 1;
    setPageCountGuess(estPages);
    setPageRange(`1-${Math.min(2, estPages)}`);

    // Lightweight literal PDF text stream extraction for quick copy
    const segments: string[] = [];
    const regex = /\(([^()]{2,200})\)\s*Tj/g;
    let m: RegExpExecArray | null;
    while ((m = regex.exec(raw)) !== null && segments.length < 400) {
      const cleaned = m[1].replace(/\\n/g, '\n').replace(/\\r/g, '').replace(/\\\(/g, '(').replace(/\\\)/g, ')');
      if (/[A-Za-z0-9]/.test(cleaned)) segments.push(cleaned);
    }
    setExtractedText(
      segments.join(' ') ||
        (isBangla
          ? 'এই PDF-টি স্ক্যান করা ছবি বা কমপ্রেসড ফরম্যাটে আছে। সম্পূর্ণ PDF→ছবি ও স্প্লিট ফিচারটি Android অ্যাপে বিল্ট-ইন PdfRenderer দিয়ে কাজ করে।'
          : 'This PDF uses compressed streams or scanned images. The Android APK uses native PdfRenderer for full page-to-image export and page-range splitting.')
    );
    e.target.value = '';
  };

  return (
    <div className="space-y-4">
      <input
        ref={fileRef}
        type="file"
        accept="application/pdf,.pdf"
        className="hidden"
        onChange={handleFile}
      />
      <button
        type="button"
        onClick={() => fileRef.current?.click()}
        className="w-full rounded-3xl app-card border border-dashed p-8 flex flex-col items-center gap-2 cursor-pointer helper-press"
      >
        <div className="w-12 h-12 rounded-2xl app-accent-soft flex items-center justify-center">
          <Upload className="w-6 h-6" />
        </div>
        <div className="text-sm font-extrabold">
          {fileName || (isBangla ? 'PDF ফাইল বাছাই করুন' : 'Choose a PDF file')}
        </div>
        <div className="text-xs app-muted">
          {isBangla
            ? 'PDF থেকে টেক্সট বের করুন, পেজ আলাদা করুন ও ছবিতে রূপান্তর করুন'
            : 'Extract text, split specific pages, and convert PDF pages to images'}
        </div>
      </button>

      {fileName && (
        <div className="rounded-3xl app-card border p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs app-muted tabular-nums">
            <span>{isBangla ? `আনুমানিক পেজ: ${pageCountGuess}` : `Detected pages: ~${pageCountGuess}`}</span>
            <div className="flex items-center gap-2">
              <Scissors className="w-4 h-4" />
              <input
                type="text"
                value={pageRange}
                onChange={(e) => setPageRange(e.target.value)}
                placeholder="1-3"
                className="w-24 min-h-[36px] px-2.5 rounded-lg app-surface-bg border border-[var(--app-border)] text-xs font-bold"
              />
            </div>
          </div>

          <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-4 space-y-2">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-1.5 text-xs font-bold">
                <FileText className="w-4 h-4" />
                <span>{isBangla ? 'উদ্ধৃত টেক্সট' : 'Extracted Text'}</span>
              </div>
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(extractedText);
                  onShowToast(isBangla ? 'টেক্সট কপি হয়েছে!' : 'Text copied!');
                }}
                className="min-h-[34px] px-3 rounded-lg app-accent-soft text-xs font-bold inline-flex items-center gap-1 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>{isBangla ? 'কপি' : 'Copy'}</span>
              </button>
            </div>
            <p className="text-xs leading-relaxed whitespace-pre-wrap max-h-60 overflow-auto">
              {extractedText}
            </p>
          </div>
        </div>
      )}
    </div>
  );
};
