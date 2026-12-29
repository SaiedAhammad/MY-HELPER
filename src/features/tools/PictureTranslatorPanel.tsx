import React, { useRef, useState } from 'react';
import { Copy, Image as ImageIcon, Loader2, Upload, Volume2 } from 'lucide-react';

const LANGUAGES = [
  { code: 'bn', label: 'বাংলা (Bengali)' },
  { code: 'en', label: 'English' },
  { code: 'hi', label: 'हिन्दी (Hindi)' },
  { code: 'ar', label: 'العربية (Arabic)' },
  { code: 'ur', label: 'اردو (Urdu)' },
  { code: 'es', label: 'Español (Spanish)' },
  { code: 'fr', label: 'Français (French)' },
  { code: 'de', label: 'Deutsch (German)' },
  { code: 'it', label: 'Italiano (Italian)' },
  { code: 'pt', label: 'Português (Portuguese)' },
  { code: 'ru', label: 'Русский (Russian)' },
  { code: 'tr', label: 'Türkçe (Turkish)' },
  { code: 'ja', label: '日本語 (Japanese)' },
  { code: 'ko', label: '한국어 (Korean)' },
  { code: 'zh-CN', label: '中文 (Chinese)' },
  { code: 'id', label: 'Bahasa Indonesia' },
  { code: 'ms', label: 'Bahasa Melayu' },
  { code: 'th', label: 'ไทย (Thai)' },
  { code: 'vi', label: 'Tiếng Việt' },
  { code: 'nl', label: 'Nederlands (Dutch)' },
  { code: 'pl', label: 'Polski (Polish)' },
  { code: 'el', label: 'Ελληνικά (Greek)' },
];

export async function googleTranslateText(text: string, targetLang: string, sourceLang = 'auto'): Promise<string> {
  const q = text.trim();
  if (!q) return '';
  const url = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=${encodeURIComponent(
    sourceLang
  )}&tl=${encodeURIComponent(targetLang)}&dt=t&q=${encodeURIComponent(q)}`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const data = await res.json();
  if (Array.isArray(data?.[0])) {
    return data[0]
      .map((seg: unknown[]) => (typeof seg?.[0] === 'string' ? seg[0] : ''))
      .join('')
      .trim();
  }
  return '';
}

interface PictureTranslatorPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const PictureTranslatorPanel: React.FC<PictureTranslatorPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const fileRef = useRef<HTMLInputElement | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [fileName, setFileName] = useState('');
  const [ocrText, setOcrText] = useState('');
  const [translatedText, setTranslatedText] = useState('');
  const [targetLang, setTargetLang] = useState('bn');
  const [ocrLoading, setOcrLoading] = useState(false);
  const [translating, setTranslating] = useState(false);
  const [ocrHint, setOcrHint] = useState<string | null>(null);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    const url = URL.createObjectURL(file);
    setPreviewUrl(url);
    setFileName(file.name);
    setTranslatedText('');
    setOcrHint(null);

    // Use browser TextDetector API when available (Chrome Android / modern WebView)
    const win = window as unknown as {
      TextDetector?: new () => { detect: (img: ImageBitmap) => Promise<Array<{ rawValue: string }>> };
    };
    if (typeof win.TextDetector === 'function') {
      setOcrLoading(true);
      try {
        const bitmap = await createImageBitmap(file);
        const detector = new win.TextDetector();
        const blocks = await detector.detect(bitmap);
        const extracted = blocks.map((b) => b.rawValue).filter(Boolean).join('\n').trim();
        setOcrText(extracted);
        if (extracted) {
          await runTranslate(extracted, targetLang);
        } else {
          setOcrHint(
            isBangla
              ? 'ছবি থেকে সরাসরি লেখা শনাক্ত হয়নি। নিচের বক্সে লিখে বা পেস্ট করে অনুবাদ করুন।'
              : 'No text detected automatically. Paste or type the text below to translate.'
          );
        }
      } catch {
        setOcrHint(
          isBangla
            ? 'এই ব্রাউজারে অটো-OCR সাপোর্ট সীমিত। নিচের বক্সে লেখা পেস্ট করুন (Android APK-তে অন-ডিভাইস ML Kit OCR চালু আছে)।'
            : 'Auto-OCR is limited in this browser. Paste text below (the Android APK includes on-device ML Kit OCR).'
        );
      } finally {
        setOcrLoading(false);
      }
    } else {
      setOcrHint(
        isBangla
          ? 'Android APK-তে ছবি বাছলে অটোমেটিক ML Kit OCR কাজ করে। এখানে চাইলে ছবির লেখা নিচে পেস্ট করে অনুবাদ করতে পারবেন।'
          : 'The Android APK runs automatic on-device ML Kit OCR on photos. Here you can paste or type text from the image to translate.'
      );
    }
  };

  const runTranslate = async (source: string, lang: string) => {
    const clean = source.trim();
    if (!clean) return;
    setTranslating(true);
    try {
      const out = await googleTranslateText(clean, lang);
      setTranslatedText(out);
    } catch {
      onShowToast(isBangla ? 'অনুবাদ হয়নি। ইন্টারনেট দেখুন।' : 'Translation failed. Check your connection.');
    } finally {
      setTranslating(false);
    }
  };

  const speakTranslated = () => {
    if (!translatedText.trim() || !('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(translatedText);
      u.lang = targetLang;
      window.speechSynthesis.speak(u);
    } catch {
      // ignore
    }
  };

  const copyOut = async (val: string) => {
    if (!val.trim()) return;
    try {
      await navigator.clipboard.writeText(val);
      onShowToast(isBangla ? 'কপি হয়েছে' : 'Copied');
    } catch {
      onShowToast(isBangla ? 'কপি করা যায়নি' : 'Could not copy');
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        <div className="flex items-center gap-3">
          <div className="w-11 h-11 rounded-2xl bg-sky-600 flex items-center justify-center text-white shrink-0">
            <ImageIcon className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-extrabold">
              {isBangla ? 'পিকচার ট্রান্সলেটর' : 'Picture Translator'}
            </h2>
            <p className="text-xs app-muted">
              {isBangla
                ? 'ছবির লেখা যেকোনো ভাষায় Google-এর মাধ্যমে অনুবাদ'
                : 'Extract & translate image text into 22+ languages via Google'}
            </p>
          </div>
        </div>

        <input
          ref={fileRef}
          type="file"
          accept="image/*"
          className="hidden"
          onChange={handleFileChange}
        />

        <button
          type="button"
          onClick={() => fileRef.current?.click()}
          className="w-full rounded-2xl border-2 border-dashed border-[var(--app-border)] hover:border-[#147D83] p-5 flex flex-col items-center justify-center gap-2 cursor-pointer transition-colors"
        >
          {previewUrl ? (
            <>
              <img
                src={previewUrl}
                alt={fileName}
                className="max-h-56 rounded-xl object-contain"
              />
              <span className="text-xs app-muted truncate max-w-full">{fileName}</span>
            </>
          ) : (
            <>
              <Upload className="w-7 h-7 app-accent-text" />
              <span className="text-sm font-bold">
                {isBangla ? 'ছবি বাছতে ট্যাপ করুন' : 'Tap to choose an image'}
              </span>
              <span className="text-[11px] app-muted">JPG, PNG, WebP</span>
            </>
          )}
        </button>

        {ocrLoading && (
          <div className="flex items-center gap-2 text-xs app-accent-text font-semibold">
            <Loader2 className="w-4 h-4 animate-spin" />
            <span>{isBangla ? 'ছবি থেকে লেখা পড়া হচ্ছে…' : 'Reading text from image…'}</span>
          </div>
        )}

        {ocrHint && (
          <p className="text-[11px] app-muted rounded-xl bg-amber-500/10 border border-amber-500/25 px-3 py-2 leading-relaxed">
            {ocrHint}
          </p>
        )}

        <div className="space-y-2">
          <label className="text-xs font-bold block">
            {isBangla ? 'ছবি থেকে পাওয়া / পেস্ট করা লেখা' : 'Extracted or pasted text'}
          </label>
          <textarea
            value={ocrText}
            onChange={(e) => setOcrText(e.target.value)}
            rows={4}
            placeholder={
              isBangla
                ? 'ছবির লেখা এখানে দেখাবে বা সরাসরি পেস্ট করুন…'
                : 'Text from the photo will appear here, or paste it manually…'
            }
            className="w-full rounded-2xl app-input border px-3.5 py-2.5 text-sm outline-none resize-y"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            value={targetLang}
            onChange={(e) => setTargetLang(e.target.value)}
            className="flex-1 min-w-[160px] rounded-xl app-input border px-3 py-2.5 text-xs font-semibold outline-none"
          >
            {LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>
                {l.label}
              </option>
            ))}
          </select>
          <button
            type="button"
            disabled={translating || !ocrText.trim()}
            onClick={() => runTranslate(ocrText, targetLang)}
            className="px-5 py-2.5 rounded-xl bg-[#147D83] text-white text-xs font-bold cursor-pointer disabled:opacity-50 helper-press flex items-center gap-1.5"
          >
            {translating && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
            <span>{isBangla ? 'অনুবাদ করুন' : 'Translate'}</span>
          </button>
        </div>
      </div>

      {translatedText && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-3">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-extrabold uppercase tracking-wider app-accent-text">
              {isBangla ? 'অনুবাদিত ফলাফল' : 'Translated Result'}
            </span>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={speakTranslated}
                className="p-2 rounded-xl app-accent-soft cursor-pointer"
                aria-label="Speak"
              >
                <Volume2 className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => copyOut(translatedText)}
                className="px-3 py-1.5 rounded-xl app-accent-soft text-xs font-bold flex items-center gap-1 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>{isBangla ? 'কপি' : 'Copy'}</span>
              </button>
            </div>
          </div>
          <p className="text-sm leading-relaxed whitespace-pre-wrap">{translatedText}</p>
        </div>
      )}
    </div>
  );
};
