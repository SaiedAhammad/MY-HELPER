import React, { useEffect, useMemo, useState } from 'react';
import { ArrowLeft, Bookmark, Copy, Search, Volume2, X } from 'lucide-react';

type DictMode = 'en_bn' | 'ar_bn' | 'bn_bn';

interface DictEntry {
  id: string;
  title: string;
  sub: string;
  meaning: string;
  ex?: string;
  pos?: string;
  cat: string;
}

interface RawDictJson {
  en_bn?: { w: string; pos?: string; pr?: string; bn: string; ex?: string; cat?: string }[];
  ar_bn?: { ar: string; tr?: string; pos?: string; bn: string; ex?: string; cat?: string }[];
  bn_bn?: { w: string; type?: string; m: string; syn?: string; ex?: string; cat?: string }[];
}

const CATS = [
  { id: 'all', en: 'All', bn: 'সব' },
  { id: 'military', en: 'Military', bn: 'মিলিটারি' },
  { id: 'work', en: 'Work', bn: 'কাজ' },
  { id: 'personal', en: 'Personal', bn: 'ব্যক্তিগত' },
  { id: 'travel', en: 'Travel', bn: 'ভ্রমণ' },
  { id: 'medical', en: 'Medical', bn: 'চিকিৎসা' },
  { id: 'food', en: 'Food', bn: 'খাবার' },
  { id: 'time', en: 'Time', bn: 'সময়' },
  { id: 'religion', en: 'Religion', bn: 'ধর্ম' },
  { id: 'general', en: 'General', bn: 'সাধারণ' },
];

interface DictionaryPanelProps {
  onClose: () => void;
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const DictionaryPanel: React.FC<DictionaryPanelProps> = ({
  onClose,
  isBangla,
  onShowToast,
}) => {
  const [raw, setRaw] = useState<RawDictJson | null>(null);
  const [loading, setLoading] = useState(true);
  const [mode, setMode] = useState<DictMode>('en_bn');
  const [cat, setCat] = useState('all');
  const [query, setQuery] = useState('');
  const [limit, setLimit] = useState(120);
  const [saved, setSaved] = useState<string[]>(() => {
    try {
      return JSON.parse(localStorage.getItem('myhelper_dict_bookmarks') || '[]');
    } catch {
      return [];
    }
  });

  useEffect(() => {
    let active = true;
    fetch('/dictionary_data.json')
      .then((r) => r.json())
      .then((d: RawDictJson) => {
        if (active) {
          setRaw(d);
          setLoading(false);
        }
      })
      .catch(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const allByMode = useMemo<Record<DictMode, DictEntry[]>>(() => {
    return {
      en_bn: (raw?.en_bn ?? []).map((x, i) => ({
        id: `en:${i}:${x.w}`,
        title: x.w,
        sub: x.pr ?? '',
        meaning: x.bn,
        ex: x.ex,
        pos: x.pos,
        cat: x.cat ?? 'general',
      })),
      ar_bn: (raw?.ar_bn ?? []).map((x, i) => ({
        id: `ar:${i}:${x.ar}`,
        title: x.ar,
        sub: x.tr ?? '',
        meaning: x.bn,
        ex: x.ex,
        pos: x.pos,
        cat: x.cat ?? 'general',
      })),
      bn_bn: (raw?.bn_bn ?? []).map((x, i) => ({
        id: `bn:${i}:${x.w}`,
        title: x.w,
        sub: x.syn ?? '',
        meaning: x.m,
        ex: x.ex,
        pos: x.type,
        cat: x.cat ?? 'general',
      })),
    };
  }, [raw]);

  const modeList = allByMode[mode];

  const catCounts = useMemo(() => {
    const m: Record<string, number> = { all: modeList.length };
    for (const item of modeList) {
      m[item.cat] = (m[item.cat] ?? 0) + 1;
    }
    return m;
  }, [modeList]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return modeList.filter((item) => {
      if (cat !== 'all' && item.cat !== cat) return false;
      if (!q) return true;
      return (
        item.title.toLowerCase().includes(q) ||
        item.meaning.toLowerCase().includes(q) ||
        item.sub.toLowerCase().includes(q)
      );
    });
  }, [modeList, cat, query]);

  const toggleSave = (id: string) => {
    setSaved((prev) => {
      const next = prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id];
      try {
        localStorage.setItem('myhelper_dict_bookmarks', JSON.stringify(next));
      } catch {
        // ignore
      }
      return next;
    });
  };

  const speak = (text: string) => {
    if (!('speechSynthesis' in window)) return;
    const u = new SpeechSynthesisUtterance(text);
    u.lang = mode === 'ar_bn' ? 'ar-SA' : mode === 'bn_bn' ? 'bn-BD' : 'en-US';
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(u);
  };

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
      <header className="flex items-center gap-3 mb-4">
        <button
          type="button"
          onClick={onClose}
          aria-label="Back"
          className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <div className="min-w-0">
          <h1 className="text-xl sm:text-2xl font-extrabold tracking-tight truncate">
            {isBangla ? 'ডিকশনারি' : 'Dictionary'}
          </h1>
          <p className="text-[11px] app-muted truncate">
            {loading
              ? isBangla ? 'লোড হচ্ছে…' : 'Loading…'
              : `${filtered.length} / ${modeList.length} ${isBangla ? 'শব্দ' : 'words'}`}
          </p>
        </div>
      </header>

      {/* Mode chips */}
      <div className="flex gap-2 overflow-x-auto pb-2">
        {([
          { id: 'en_bn', label: `EN → বাংলা (${allByMode.en_bn.length})` },
          { id: 'ar_bn', label: `عربي → বাংলা (${allByMode.ar_bn.length})` },
          { id: 'bn_bn', label: `বাংলা → বাংলা (${allByMode.bn_bn.length})` },
        ] as { id: DictMode; label: string }[]).map((m) => (
          <button
            key={m.id}
            type="button"
            onClick={() => { setMode(m.id); setCat('all'); setLimit(120); }}
            className={`px-3.5 py-2 rounded-2xl text-xs font-bold whitespace-nowrap cursor-pointer border transition-colors ${
              mode === m.id
                ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black border-transparent'
                : 'app-card border-[var(--app-border)]'
            }`}
          >
            {m.label}
          </button>
        ))}
      </div>

      {/* Category chips */}
      <div className="flex gap-1.5 overflow-x-auto pb-3">
        {CATS.map((c) => {
          const count = catCounts[c.id] ?? 0;
          if (c.id !== 'all' && count === 0) return null;
          return (
            <button
              key={c.id}
              type="button"
              onClick={() => { setCat(c.id); setLimit(120); }}
              className={`px-3 py-1.5 rounded-full text-[11px] font-bold whitespace-nowrap cursor-pointer border ${
                cat === c.id
                  ? 'app-accent-soft border-[#147D83]/40 dark:border-[#7FF0E8]/40'
                  : 'app-surface-bg border-[var(--app-border)] app-muted'
              }`}
            >
              {isBangla ? c.bn : c.en} ({count})
            </button>
          );
        })}
      </div>

      {/* Search */}
      <div className="relative mb-4">
        <Search className="w-4 h-4 app-muted absolute left-3.5 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder={isBangla ? 'শব্দ খুঁজুন…' : 'Search words…'}
          className="w-full min-h-[46px] pl-10 pr-10 rounded-2xl app-card border text-sm focus:outline-none focus:border-teal-400"
        />
        {query && (
          <button
            type="button"
            onClick={() => setQuery('')}
            className="absolute right-3 top-1/2 -translate-y-1/2 p-1 app-muted cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Word list */}
      <div className="space-y-2.5">
        {filtered.slice(0, limit).map((item) => (
          <div key={item.id} className="rounded-2xl app-card border p-3.5 space-y-1.5">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <div className="flex flex-wrap items-baseline gap-2">
                  <span className="text-base font-extrabold">{item.title}</span>
                  {item.pos && <span className="text-[10px] font-bold app-accent-text uppercase">{item.pos}</span>}
                </div>
                {item.sub && <div className="text-[11px] app-muted">{item.sub}</div>}
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button type="button" onClick={() => speak(item.title)} className="p-1.5 rounded-lg app-muted hover:text-teal-400 cursor-pointer" aria-label="Speak">
                  <Volume2 className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard?.writeText(`${item.title} — ${item.meaning}`).catch(() => undefined);
                    onShowToast(isBangla ? 'কপি হয়েছে' : 'Copied');
                  }}
                  className="p-1.5 rounded-lg app-muted hover:text-teal-400 cursor-pointer"
                  aria-label="Copy"
                >
                  <Copy className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => toggleSave(item.id)}
                  className={`p-1.5 rounded-lg cursor-pointer ${saved.includes(item.id) ? 'text-amber-400' : 'app-muted'}`}
                  aria-label="Bookmark"
                >
                  <Bookmark className="w-4 h-4" fill={saved.includes(item.id) ? 'currentColor' : 'none'} />
                </button>
              </div>
            </div>
            <div className="text-sm font-semibold">{item.meaning}</div>
            {item.ex && <p className="text-xs app-muted italic">{item.ex}</p>}
          </div>
        ))}
      </div>

      {filtered.length > limit && (
        <div className="mt-4 flex items-center justify-center gap-2">
          <button
            type="button"
            onClick={() => setLimit((l) => l + 200)}
            className="min-h-[44px] px-5 rounded-2xl app-accent-soft text-xs font-bold cursor-pointer helper-press"
          >
            {isBangla ? `আরও দেখান (+২০০)` : 'Load more (+200)'}
          </button>
          <button
            type="button"
            onClick={() => setLimit(filtered.length)}
            className="min-h-[44px] px-4 rounded-2xl app-card border text-xs font-bold cursor-pointer helper-press"
          >
            {isBangla ? `সব দেখুন (${filtered.length})` : `Show all (${filtered.length})`}
          </button>
        </div>
      )}
    </div>
  );
};
