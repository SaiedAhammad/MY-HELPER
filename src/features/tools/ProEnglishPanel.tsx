import React, { useState } from 'react';
import { Briefcase, Copy, Loader2, Sparkles } from 'lucide-react';
import { googleTranslateText } from './PictureTranslatorPanel';

type ToneId = 'formal' | 'friendly' | 'proposal' | 'update' | 'short' | 'grammar';

interface ToneOption {
  id: ToneId;
  labelEn: string;
  labelBn: string;
}

const TONES: ToneOption[] = [
  { id: 'formal', labelEn: 'Formal Client', labelBn: 'ফর্মাল ক্লায়েন্ট' },
  { id: 'friendly', labelEn: 'Friendly Pro', labelBn: 'বন্ধুত্বপূর্ণ প্রো' },
  { id: 'proposal', labelEn: 'Proposal / Pitch', labelBn: 'প্রপোজাল / পিচ' },
  { id: 'update', labelEn: 'Progress / Delay', labelBn: 'আপডেট / সময়' },
  { id: 'short', labelEn: 'Short & Quick', labelBn: 'সংক্ষিপ্ত' },
  { id: 'grammar', labelEn: 'Grammar Fix', labelBn: 'গ্রামার ফিক্স' },
];

const QUICK_PHRASES = [
  {
    labelBn: 'কাজ শুরু করছি',
    labelEn: 'Starting work',
    text: 'আমি এখনই কাজটা শুরু করছি এবং আপডেট জানাবো।',
  },
  {
    labelBn: 'ফাইল পাঠিয়েছি',
    labelEn: 'Files sent',
    text: 'আমি কাজ শেষ করে ফাইলগুলো পাঠিয়েছি। দেখে জানাবেন কোনো পরিবর্তন লাগলে।',
  },
  {
    labelBn: 'আরও একটু সময় লাগবে',
    labelEn: 'Need more time',
    text: 'ভালো কোয়ালিটির জন্য আমার আরও কিছু সময় লাগবে। কালকের মধ্যে দিয়ে দিবো।',
  },
  {
    labelBn: 'বিস্তারিত জানতে চাই',
    labelEn: 'Ask details',
    text: 'আপনি কি অনুগ্রহ করে কাজের বিস্তারিত রিকোয়ারমেন্ট ও ডেডলাইন শেয়ার করতে পারবেন?',
  },
];

function polishEnglish(raw: string, tone: ToneId): string {
  let clean = raw
    .trim()
    .replace(/\s+/g, ' ')
    .replace(/\bi\b/g, 'I')
    .replace(/\bim\b/gi, "I'm")
    .replace(/\bdont\b/gi, "don't")
    .replace(/\bcant\b/gi, "can't")
    .replace(/\bwont\b/gi, "won't")
    .replace(/\bplz\b|\bpls\b/gi, 'please')
    .replace(/\bu\b/gi, 'you')
    .replace(/\bur\b/gi, 'your')
    .replace(/\bthx\b|\bty\b/gi, 'thank you')
    .replace(/\basap\b/gi, 'as soon as possible')
    .replace(/\bwanna\b/gi, 'would like to')
    .replace(/\bgonna\b/gi, 'going to')
    .replace(/\bgotcha\b/gi, 'understood')
    .replace(/\s+([,.!?])/g, '$1');

  if (clean && !/[.!?]$/.test(clean)) {
    clean += '.';
  }
  if (clean.length > 0) {
    clean = clean.charAt(0).toUpperCase() + clean.slice(1);
  }

  switch (tone) {
    case 'formal':
      return `Hello,\n\nI hope you are doing well. ${clean} Please let me know if you have any questions or need further clarification.\n\nBest regards,`;
    case 'friendly':
      return `Hi there,\n\nThanks for reaching out! ${clean} Feel free to message me anytime if you need anything else.\n\nBest,`;
    case 'proposal':
      return `Hello,\n\nI carefully reviewed your requirements and would be glad to help with this project. ${clean} I focus on clear communication, clean results, and on-time delivery.\n\nLooking forward to working with you!\n\nBest regards,`;
    case 'update':
      return `Hi,\n\nQuick update regarding your project: ${clean} Thank you for your patience and understanding—I will keep you posted at every milestone.\n\nBest regards,`;
    case 'short':
      return clean;
    case 'grammar':
    default:
      return clean;
  }
}

interface ProEnglishPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const ProEnglishPanel: React.FC<ProEnglishPanelProps> = ({ isBangla, onShowToast }) => {
  const [input, setInput] = useState('');
  const [tone, setTone] = useState<ToneId>('formal');
  const [output, setOutput] = useState('');
  const [translatedBase, setTranslatedBase] = useState('');
  const [loading, setLoading] = useState(false);

  const generate = async (overrideInput?: string, overrideTone?: ToneId) => {
    const source = (overrideInput ?? input).trim();
    const activeTone = overrideTone ?? tone;
    if (!source) return;
    setLoading(true);
    try {
      const hasNonAscii = /[^\u0000-\u007F]/.test(source);
      const englishDraft = hasNonAscii
        ? await googleTranslateText(source, 'en', 'auto')
        : source;
      setTranslatedBase(englishDraft);
      setOutput(polishEnglish(englishDraft, activeTone));
    } catch {
      onShowToast(
        isBangla ? 'অনুবাদ হয়নি। ইন্টারনেট সংযোগ দেখুন।' : 'Could not translate right now. Check connection.'
      );
    } finally {
      setLoading(false);
    }
  };

  const copyText = async (val: string) => {
    if (!val.trim()) return;
    try {
      await navigator.clipboard.writeText(val);
      onShowToast(isBangla ? 'ক্লায়েন্ট মেসেজ কপি হয়েছে' : 'Message copied');
    } catch {
      onShowToast(isBangla ? 'কপি করা যায়নি' : 'Could not copy');
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        <div className="flex items-center gap-3">
          <div className="w-11 h-11 rounded-2xl bg-emerald-600 flex items-center justify-center text-white shrink-0">
            <Briefcase className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-base font-extrabold">
              {isBangla ? 'প্রফেশনাল ইংলিশ' : 'Professional English'}
            </h2>
            <p className="text-xs app-muted">
              {isBangla
                ? 'বাংলায় লিখুন → ক্লায়েন্টকে পাঠানোর মতো সুন্দর ইংরেজি'
                : 'Write in Bengali or rough English → client-ready message'}
            </p>
          </div>
        </div>

        {/* Quick phrase chips */}
        <div className="flex flex-wrap gap-2">
          {QUICK_PHRASES.map((p) => (
            <button
              key={p.labelEn}
              type="button"
              onClick={() => {
                setInput(p.text);
                generate(p.text, tone);
              }}
              className="px-3 py-1.5 rounded-xl border border-[var(--app-border)] text-[11px] font-semibold hover:border-[#147D83] cursor-pointer"
            >
              {isBangla ? p.labelBn : p.labelEn}
            </button>
          ))}
        </div>

        <textarea
          value={input}
          onChange={(e) => setInput(e.target.value)}
          rows={4}
          placeholder={
            isBangla
              ? 'এখানে বাংলায় বা সাধারণ ইংরেজিতে লিখুন (যেমন: আমি কাজটা কালকে শেষ করে পাঠাবো)…'
              : 'Type in Bengali or casual English (e.g., I will finish and send the work tomorrow)…'
          }
          className="w-full rounded-2xl app-input border px-3.5 py-3 text-sm outline-none resize-y"
        />

        {/* Tone picker */}
        <div className="grid grid-cols-2 sm:grid-cols-3 gap-2">
          {TONES.map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => {
                setTone(t.id);
                if (translatedBase) {
                  setOutput(polishEnglish(translatedBase, t.id));
                }
              }}
              className={`px-3 py-2 rounded-xl border text-xs font-bold cursor-pointer transition-colors ${
                tone === t.id
                  ? 'bg-[#147D83] text-white border-[#147D83]'
                  : 'border-[var(--app-border)] hover:border-[#147D83]/60'
              }`}
            >
              {isBangla ? t.labelBn : t.labelEn}
            </button>
          ))}
        </div>

        <button
          type="button"
          disabled={loading || !input.trim()}
          onClick={() => generate()}
          className="w-full py-3 rounded-2xl bg-[#147D83] text-white text-sm font-extrabold flex items-center justify-center gap-2 cursor-pointer disabled:opacity-50 helper-press"
        >
          {loading ? <Loader2 className="w-4 h-4 animate-spin" /> : <Sparkles className="w-4 h-4" />}
          <span>{isBangla ? 'প্রফেশনাল ইংরেজি বানান' : 'Generate Professional English'}</span>
        </button>
      </div>

      {output && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-3">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-extrabold uppercase tracking-wider text-emerald-600 dark:text-emerald-400">
              {isBangla ? 'ক্লায়েন্টের জন্য প্রস্তুত' : 'Ready to Send'}
            </span>
            <button
              type="button"
              onClick={() => copyText(output)}
              className="px-3.5 py-1.5 rounded-xl bg-emerald-600 text-white text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <Copy className="w-3.5 h-3.5" />
              <span>{isBangla ? 'কপি' : 'Copy'}</span>
            </button>
          </div>
          <p className="text-sm leading-relaxed whitespace-pre-wrap">{output}</p>
        </div>
      )}
    </div>
  );
};
