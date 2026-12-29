import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  ArrowLeftRight,
  ClipboardPaste,
  Clock,
  Copy,
  Languages,
  Loader2,
  Share2,
  Trash2,
  Volume2,
  X,
} from 'lucide-react';

interface LangOption {
  code: string;
  label: string;
  ttsTag: string;
}

const SOURCE_LANGUAGES: LangOption[] = [
  { code: 'auto', label: 'Auto Detect', ttsTag: 'en-US' },
  { code: 'bn', label: 'বাংলা (Bengali)', ttsTag: 'bn-BD' },
  { code: 'en', label: 'English', ttsTag: 'en-US' },
  { code: 'hi', label: 'हिन्दी (Hindi)', ttsTag: 'hi-IN' },
  { code: 'ar', label: 'العربية (Arabic)', ttsTag: 'ar-SA' },
  { code: 'ur', label: 'اردو (Urdu)', ttsTag: 'ur-PK' },
  { code: 'es', label: 'Español (Spanish)', ttsTag: 'es-ES' },
  { code: 'fr', label: 'Français (French)', ttsTag: 'fr-FR' },
  { code: 'de', label: 'Deutsch (German)', ttsTag: 'de-DE' },
  { code: 'it', label: 'Italiano (Italian)', ttsTag: 'it-IT' },
  { code: 'pt', label: 'Português (Portuguese)', ttsTag: 'pt-BR' },
  { code: 'ru', label: 'Русский (Russian)', ttsTag: 'ru-RU' },
  { code: 'tr', label: 'Türkçe (Turkish)', ttsTag: 'tr-TR' },
  { code: 'ja', label: '日本語 (Japanese)', ttsTag: 'ja-JP' },
  { code: 'ko', label: '한국어 (Korean)', ttsTag: 'ko-KR' },
  { code: 'zh-CN', label: '中文 (Chinese)', ttsTag: 'zh-CN' },
  { code: 'id', label: 'Bahasa Indonesia', ttsTag: 'id-ID' },
  { code: 'ms', label: 'Bahasa Melayu', ttsTag: 'ms-MY' },
  { code: 'th', label: 'ไทย (Thai)', ttsTag: 'th-TH' },
  { code: 'vi', label: 'Tiếng Việt', ttsTag: 'vi-VN' },
  { code: 'nl', label: 'Nederlands (Dutch)', ttsTag: 'nl-NL' },
  { code: 'pl', label: 'Polski (Polish)', ttsTag: 'pl-PL' },
  { code: 'el', label: 'Ελληνικά (Greek)', ttsTag: 'el-GR' },
];

const TARGET_LANGUAGES = SOURCE_LANGUAGES.filter((l) => l.code !== 'auto');

interface TranslationHistoryItem {
  id: string;
  sourceText: string;
  translatedText: string;
  sourceLang: string;
  targetLang: string;
  timestamp: number;
}

const HISTORY_STORAGE_KEY = 'myhelper_text_translate_history';

function loadHistory(): TranslationHistoryItem[] {
  try {
    const raw = localStorage.getItem(HISTORY_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.slice(0, 20) : [];
  } catch {
    return [];
  }
}

function saveHistory(items: TranslationHistoryItem[]) {
  try {
    localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(items.slice(0, 20)));
  } catch {
    // ignore storage errors
  }
}

async function translateWithFallback(
  text: string,
  sourceLang: string,
  targetLang: string
): Promise<{ translated: string; detectedSource: string }> {
  const q = text.trim();
  if (!q) return { translated: '', detectedSource: sourceLang };

  // Primary: free public Google Translate gtx endpoint
  try {
    const url = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=${encodeURIComponent(
      sourceLang
    )}&tl=${encodeURIComponent(targetLang)}&dt=t&q=${encodeURIComponent(q)}`;
    const res = await fetch(url);
    if (res.ok) {
      const data = await res.json();
      if (Array.isArray(data?.[0])) {
        const translated = data[0]
          .map((seg: unknown[]) => (typeof seg?.[0] === 'string' ? seg[0] : ''))
          .join('')
          .trim();
        const detectedSource = typeof data?.[2] === 'string' ? data[2] : sourceLang;
        if (translated) return { translated, detectedSource };
      }
    }
  } catch {
    // Fallback below
  }

  // Fallback: free MyMemory API
  const pairSource = sourceLang === 'auto' ? 'autodetect' : sourceLang;
  const fallbackUrl = `https://api.mymemory.translated.net/get?q=${encodeURIComponent(
    q.slice(0, 500)
  )}&langpair=${encodeURIComponent(`${pairSource}|${targetLang}`)}`;
  const res = await fetch(fallbackUrl);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const data = await res.json();
  const translated =
    typeof data?.responseData?.translatedText === 'string'
      ? data.responseData.translatedText.trim()
      : '';
  if (!translated) throw new Error('Empty translation');
  return { translated, detectedSource: sourceLang };
}

function getLangLabel(code: string): string {
  const found = SOURCE_LANGUAGES.find((l) => l.code.toLowerCase() === code.toLowerCase());
  return found ? found.label : code.toUpperCase();
}

function getTtsTag(code: string): string {
  const found = SOURCE_LANGUAGES.find((l) => l.code.toLowerCase() === code.toLowerCase());
  return found ? found.ttsTag : code;
}

const QUICK_PHRASES_BN = [
  'কেমন আছেন?',
  'ধন্যবাদ, খুব ভালো লাগলো।',
  'দয়া করে একটু সময় দিন।',
  'আমি কাজটি শেষ করে জানাচ্ছি।',
];

const QUICK_PHRASES_EN = [
  'How are you doing today?',
  'Thank you for your help!',
  'Please send me the details.',
  'I will update you shortly.',
];

interface TextTranslatorPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const TextTranslatorPanel: React.FC<TextTranslatorPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [sourceLang, setSourceLang] = useState<string>('auto');
  const [targetLang, setTargetLang] = useState<string>(isBangla ? 'en' : 'bn');
  const [detectedLang, setDetectedLang] = useState<string>('');
  const [inputText, setInputText] = useState('');
  const [outputText, setOutputText] = useState('');
  const [autoTranslate, setAutoTranslate] = useState(true);
  const [loading, setLoading] = useState(false);
  const [history, setHistory] = useState<TranslationHistoryItem[]>(() => loadHistory());
  const requestIdRef = useRef(0);

  const runTranslate = useCallback(
    async (text: string, sl: string, tl: string, recordHistory: boolean) => {
      const clean = text.trim();
      if (!clean) {
        setOutputText('');
        setDetectedLang('');
        return;
      }
      const reqId = ++requestIdRef.current;
      setLoading(true);
      try {
        const { translated, detectedSource } = await translateWithFallback(clean, sl, tl);
        if (reqId !== requestIdRef.current) return;
        setOutputText(translated);
        setDetectedLang(detectedSource);
        if (recordHistory && translated) {
          const item: TranslationHistoryItem = {
            id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
            sourceText: clean,
            translatedText: translated,
            sourceLang: sl === 'auto' ? detectedSource || 'auto' : sl,
            targetLang: tl,
            timestamp: Date.now(),
          };
          setHistory((prev) => {
            const deduped = prev.filter(
              (h) =>
                !(
                  h.sourceText === item.sourceText &&
                  h.targetLang === item.targetLang
                )
            );
            const next = [item, ...deduped].slice(0, 20);
            saveHistory(next);
            return next;
          });
        }
      } catch {
        if (reqId === requestIdRef.current) {
          onShowToast(
            isBangla ? 'অনুবাদ করা যায়নি। ইন্টারনেট দেখুন।' : 'Translation failed. Check your connection.'
          );
        }
      } finally {
        if (reqId === requestIdRef.current) setLoading(false);
      }
    },
    [isBangla, onShowToast]
  );

  // Debounced auto-translate when typing
  useEffect(() => {
    if (!autoTranslate) return;
    if (!inputText.trim()) {
      setOutputText('');
      setDetectedLang('');
      return;
    }
    const timer = window.setTimeout(() => {
      runTranslate(inputText, sourceLang, targetLang, false);
    }, 600);
    return () => window.clearTimeout(timer);
  }, [autoTranslate, inputText, sourceLang, targetLang, runTranslate]);

  const handleSwap = () => {
    const resolvedSource =
      sourceLang === 'auto'
        ? detectedLang && detectedLang !== 'auto'
          ? detectedLang
          : targetLang === 'bn'
            ? 'en'
            : 'bn'
        : sourceLang;
    const newSource = targetLang;
    const newTarget = resolvedSource === targetLang ? (targetLang === 'bn' ? 'en' : 'bn') : resolvedSource;
    setSourceLang(newSource);
    setTargetLang(newTarget);
    if (outputText.trim()) {
      setInputText(outputText);
      setOutputText(inputText);
      setDetectedLang('');
    }
  };

  const handlePaste = async () => {
    try {
      const clip = await navigator.clipboard.readText();
      if (clip) {
        setInputText(clip.slice(0, 5000));
        runTranslate(clip.slice(0, 5000), sourceLang, targetLang, true);
      }
    } catch {
      onShowToast(isBangla ? 'ক্লিপবোর্ড থেকে পেস্ট করা যায়নি' : 'Could not paste from clipboard');
    }
  };

  const handleCopy = async (val: string) => {
    if (!val.trim()) return;
    try {
      await navigator.clipboard.writeText(val);
      onShowToast(isBangla ? 'কপি হয়েছে' : 'Copied');
    } catch {
      onShowToast(isBangla ? 'কপি করা যায়নি' : 'Could not copy');
    }
  };

  const handleShare = async (val: string) => {
    if (!val.trim()) return;
    if (navigator.share) {
      try {
        await navigator.share({ text: val });
        return;
      } catch {
        // user cancelled or unavailable
      }
    }
    handleCopy(val);
  };

  const speak = (text: string, langCode: string) => {
    if (!text.trim() || !('speechSynthesis' in window)) return;
    try {
      window.speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text);
      u.lang = getTtsTag(langCode);
      window.speechSynthesis.speak(u);
    } catch {
      // ignore
    }
  };

  const quickPhrases = sourceLang === 'en' ? QUICK_PHRASES_EN : sourceLang === 'bn' ? QUICK_PHRASES_BN : isBangla ? QUICK_PHRASES_BN : QUICK_PHRASES_EN;

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        {/* Header */}
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <div
              className="w-11 h-11 rounded-2xl flex items-center justify-center text-white shrink-0 shadow-md"
              style={{
                background: 'linear-gradient(135deg, #06B6D4 0%, #2563EB 100%)',
                boxShadow: '0 6px 16px -4px rgba(37, 99, 235, 0.45)',
              }}
            >
              <Languages className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <h2 className="text-base font-extrabold truncate">
                {isBangla ? 'টেক্সট ট্রান্সলেটর' : 'Text Translator'}
              </h2>
              <p className="text-xs app-muted truncate">
                {isBangla ? 'লিখে বা পেস্ট করে দ্রুত অনুবাদ (২২+ ভাষা)' : 'Instant text-to-text translation in 22+ languages'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setAutoTranslate((v) => !v)}
            className={`px-2.5 py-1 rounded-full text-[11px] font-bold border cursor-pointer transition-colors shrink-0 ${
              autoTranslate
                ? 'bg-[#147D83]/15 border-[#147D83]/50 app-accent-text'
                : 'app-input app-muted'
            }`}
          >
            {isBangla ? (autoTranslate ? 'অটো: চালু' : 'অটো: বন্ধ') : autoTranslate ? 'Auto: ON' : 'Auto: OFF'}
          </button>
        </div>

        {/* Source <-> Target bar */}
        <div className="flex items-center gap-2">
          <select
            value={sourceLang}
            onChange={(e) => setSourceLang(e.target.value)}
            className="flex-1 min-w-0 rounded-2xl app-input border px-3 py-2.5 text-xs font-bold outline-none"
          >
            {SOURCE_LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>
                {l.label}
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={handleSwap}
            aria-label={isBangla ? 'ভাষা বদলান' : 'Swap languages'}
            className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0 cursor-pointer helper-press"
          >
            <ArrowLeftRight className="w-4 h-4" />
          </button>

          <select
            value={targetLang}
            onChange={(e) => setTargetLang(e.target.value)}
            className="flex-1 min-w-0 rounded-2xl app-input border px-3 py-2.5 text-xs font-bold outline-none"
          >
            {TARGET_LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>
                {l.label}
              </option>
            ))}
          </select>
        </div>

        {/* Source Input */}
        <div className="rounded-2xl app-input border p-3 space-y-2">
          <textarea
            value={inputText}
            onChange={(e) => setInputText(e.target.value.slice(0, 5000))}
            rows={4}
            placeholder={
              isBangla
                ? 'যে লেখাটি অনুবাদ করতে চান তা এখানে লিখুন বা পেস্ট করুন…'
                : 'Type or paste text to translate…'
            }
            className="w-full bg-transparent text-sm leading-relaxed outline-none resize-y"
          />
          <div className="flex items-center justify-between gap-2 pt-1 border-t border-[var(--app-border)]/60">
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={handlePaste}
                className="px-2.5 py-1 rounded-xl app-accent-soft text-[11px] font-bold flex items-center gap-1 cursor-pointer"
              >
                <ClipboardPaste className="w-3.5 h-3.5" />
                <span>{isBangla ? 'পেস্ট' : 'Paste'}</span>
              </button>
              {inputText.trim() && (
                <>
                  <button
                    type="button"
                    onClick={() => speak(inputText, sourceLang === 'auto' ? detectedLang || 'en' : sourceLang)}
                    className="p-1.5 rounded-xl app-accent-soft cursor-pointer"
                    aria-label="Speak source"
                  >
                    <Volume2 className="w-3.5 h-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setInputText('');
                      setOutputText('');
                      setDetectedLang('');
                    }}
                    className="p-1.5 rounded-xl hover:bg-red-500/15 text-red-500 cursor-pointer"
                    aria-label="Clear"
                  >
                    <X className="w-3.5 h-3.5" />
                  </button>
                </>
              )}
            </div>
            <span className="text-[11px] app-muted tabular-nums">{inputText.length} / 5000</span>
          </div>
        </div>

        {/* Translate action */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            disabled={!inputText.trim() || loading}
            onClick={() => runTranslate(inputText, sourceLang, targetLang, true)}
            className="flex-1 min-w-[140px] py-2.5 px-4 rounded-2xl bg-[#147D83] text-white text-sm font-bold flex items-center justify-center gap-2 cursor-pointer disabled:opacity-50 helper-press"
          >
            {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : <Languages className="w-4 h-4" />}
            <span>{isBangla ? 'অনুবাদ করুন' : 'Translate'}</span>
          </button>
        </div>

        {/* Quick phrases */}
        <div className="flex flex-wrap gap-1.5">
          {quickPhrases.map((phrase) => (
            <button
              key={phrase}
              type="button"
              onClick={() => {
                setInputText(phrase);
                runTranslate(phrase, sourceLang, targetLang, true);
              }}
              className="px-2.5 py-1 rounded-full text-[11px] font-medium app-input border hover:border-[#147D83]/60 cursor-pointer transition-colors"
            >
              {phrase}
            </button>
          ))}
        </div>
      </div>

      {/* Translated Output Card */}
      {(outputText || loading) && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-3 border-[#147D83]/35">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 min-w-0">
              <span className="text-xs font-extrabold uppercase tracking-wider app-accent-text truncate">
                {getLangLabel(targetLang)}
              </span>
              {sourceLang === 'auto' && detectedLang && (
                <span className="text-[10px] app-muted font-semibold truncate">
                  ← {getLangLabel(detectedLang)}
                </span>
              )}
            </div>
            <div className="flex items-center gap-1.5 shrink-0">
              <button
                type="button"
                onClick={() => speak(outputText, targetLang)}
                disabled={!outputText}
                className="p-2 rounded-xl app-accent-soft cursor-pointer disabled:opacity-40"
                aria-label="Speak translation"
              >
                <Volume2 className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => handleShare(outputText)}
                disabled={!outputText}
                className="p-2 rounded-xl app-accent-soft cursor-pointer disabled:opacity-40"
                aria-label="Share translation"
              >
                <Share2 className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => handleCopy(outputText)}
                disabled={!outputText}
                className="px-3 py-1.5 rounded-xl app-accent-soft text-xs font-bold flex items-center gap-1 cursor-pointer disabled:opacity-40"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>{isBangla ? 'কপি' : 'Copy'}</span>
              </button>
            </div>
          </div>

          {loading && !outputText ? (
            <div className="flex items-center gap-2 text-xs app-muted py-2">
              <Loader2 className="w-4 h-4 animate-spin app-accent-text" />
              <span>{isBangla ? 'অনুবাদ হচ্ছে…' : 'Translating…'}</span>
            </div>
          ) : (
            <p className="text-base leading-relaxed whitespace-pre-wrap font-medium">{outputText}</p>
          )}
        </div>
      )}

      {/* Recent History */}
      {history.length > 0 && (
        <div className="rounded-3xl app-card border p-4 soft-3d-card space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-xs font-extrabold uppercase tracking-wider app-muted">
              <Clock className="w-3.5 h-3.5" />
              <span>{isBangla ? 'সাম্প্রতিক অনুবাদ' : 'Recent Translations'}</span>
            </div>
            <button
              type="button"
              onClick={() => {
                setHistory([]);
                saveHistory([]);
              }}
              className="text-[11px] font-bold text-red-500 flex items-center gap-1 cursor-pointer"
            >
              <Trash2 className="w-3 h-3" />
              <span>{isBangla ? 'সব মুছুন' : 'Clear'}</span>
            </button>
          </div>
          <div className="space-y-2">
            {history.slice(0, 6).map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => {
                  setSourceLang(item.sourceLang || 'auto');
                  setTargetLang(item.targetLang);
                  setInputText(item.sourceText);
                  setOutputText(item.translatedText);
                  setDetectedLang('');
                }}
                className="w-full text-left rounded-2xl app-input border p-3 hover:border-[#147D83]/50 cursor-pointer transition-colors"
              >
                <div className="text-[10px] app-muted font-bold mb-1">
                  {getLangLabel(item.sourceLang)} → {getLangLabel(item.targetLang)}
                </div>
                <div className="text-xs font-semibold truncate">{item.sourceText}</div>
                <div className="text-xs app-accent-text truncate mt-0.5">{item.translatedText}</div>
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
