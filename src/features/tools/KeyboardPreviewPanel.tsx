import React, { useMemo, useRef, useState } from 'react';
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  Clipboard,
  Columns2,
  Delete,
  CornerDownLeft,
  GripHorizontal,
  LayoutGrid,
  Mic,
  Maximize2,
  Move,
  Palette,
  Pin,
  RotateCcw,
  Scissors,
  Copy,
  Smile,
  Sparkles,
  Trash2,
  Type,
  X,
  ArrowUpFromDot,
} from 'lucide-react';

type Lang = 'en' | 'bn' | 'ar';
type Page = 'alpha' | 'sym1' | 'sym2' | 'numpad';
type LayoutMode = 'normal' | 'floating' | 'split' | 'left' | 'right';
type PanelMode = 'keys' | 'tools' | 'emoji' | 'gif' | 'kitchen' | 'clipboard' | 'edit' | 'resize' | 'theme';

interface KeyDef {
  main: string;
  shift?: string;
  hint?: string;
  value?: string;
  shiftValue?: string;
  action?: 'shift' | 'back' | 'sym1' | 'sym2' | 'alpha' | 'emoji' | 'space' | 'enter' | 'numpad';
  weight?: number;
  longOptions?: string[];
  shortcut?: 'copy' | 'paste' | 'cut' | 'all' | 'undo';
}

interface ThemeSpec {
  id: string;
  label: string;
  bg: string;
  keyBg: string;
  keySpecial: string;
  text: string;
  hint: string;
  accent: string;
  accentText: string;
  border: string;
}

const THEMES: ThemeSpec[] = [
  { id: 'dark', label: 'Dark', bg: '#111318', keyBg: '#232730', keySpecial: '#1A1D24', text: '#F8FAFC', hint: '#94A3B8', accent: '#5EEAD4', accentText: '#042F2E', border: '#2A2F3A' },
  { id: 'light', label: 'Light', bg: '#ECEFF4', keyBg: '#FFFFFF', keySpecial: '#DCE2EA', text: '#0F172A', hint: '#64748B', accent: '#2563EB', accentText: '#FFFFFF', border: '#D1D5DB' },
  { id: 'amoled', label: 'AMOLED', bg: '#000000', keyBg: '#16181D', keySpecial: '#0D0F12', text: '#FFFFFF', hint: '#7E8696', accent: '#38BDF8', accentText: '#082F49', border: '#1F232A' },
  { id: 'teal', label: 'Teal', bg: '#0B1B20', keyBg: '#152E36', keySpecial: '#0F242B', text: '#F0FDFA', hint: '#5EEAD4', accent: '#2DD4BF', accentText: '#042F2E', border: '#1C4550' },
  { id: 'ocean', label: 'Ocean', bg: '#0F172A', keyBg: '#1E293B', keySpecial: '#172033', text: '#E0F2FE', hint: '#7DD3FC', accent: '#3B82F6', accentText: '#FFFFFF', border: '#253449' },
  { id: 'forest', label: 'Forest', bg: '#0A1A14', keyBg: '#132E24', keySpecial: '#0E231B', text: '#ECFDF5', hint: '#6EE7B7', accent: '#10B981', accentText: '#022C22', border: '#1E4637' },
];

const LANG_ORDER: Lang[] = ['en', 'bn', 'ar'];
const LANG_LABEL: Record<Lang, string> = { en: 'English', bn: 'প্রভাত', ar: 'العربية' };

const GIF_LIST = [
  'hello', 'love', 'thanks', 'haha', 'wow', 'ok', 'sorry', 'bye',
  'fire', 'cool', 'yes', 'no', 'good', 'wait', 'congrats', 'miss',
];

const EMOJI_GROUPS: { title: string; list: string[] }[] = [
  {
    title: 'Smileys',
    list: ['😀','😁','😂','🤣','😃','😄','😅','😆','😉','😊','😋','😎','😍','🥰','😘','😗','🙂','🤗','🤩','🤔','🫡','😐','😑','🙄','😏','😌','😴','🤤','😷','🤒','🤕','🥳','🥺','😭','😤','😠','😡','🤯','😳','🥵','🥶','😱','😨','😢','🤭','🤫','🤥','😇','🤠','🤡','🥹','🫠','🫶'],
  },
  {
    title: 'Hands',
    list: ['👍','👎','👏','🙌','👐','🤲','🤝','🙏','✌️','🤞','🤟','🤘','👌','🤌','🤏','👈','👉','👆','👇','☝️','✋','🤚','🖐️','👋','🤙','💪','❤️','🧡','💛','💚','💙','💜','🖤','🤍','🤎','💔','❣️','💕','💞','💓','💗','💖','💘','💝','🔥','✨','💯','⭐','🌟','💥'],
  },
  {
    title: 'Daily',
    list: ['☕','🍵','🥤','🍕','🍔','🍟','🍗','🍚','🍛','🍜','🍰','🎂','🍫','🍎','🍌','🥭','🍉','🍇','🍓','🌹','🌸','🌺','🌻','🌙','☀️','🌈','⛈️','❄️','✈️','🚗','🚲','🏠','🕌','🎓','💼','📚','📱','💻','🎧','⚽','🎮','🎁','🎉','🎊','💎','👑','🔑','✅','❌','⚠️'],
  },
];

const KITCHEN_BASES = ['😀','😂','😍','🥺','😎','😭','🤔','🔥','❤️','💀','🥳','🤩','😴','😡','👻','🙏'];

function emojiCodepoint(e: string): string {
  const parts: string[] = [];
  for (const ch of Array.from(e)) {
    const cp = ch.codePointAt(0);
    if (cp && cp !== 0xfe0f) parts.push(`u${cp.toString(16)}`);
  }
  return parts.join('-');
}

function getAlphaRows(lang: Lang, shifted: boolean, showNumRow: boolean): KeyDef[][] {
  const numRow: KeyDef[] =
    lang === 'bn'
      ? ['১','২','৩','৪','৫','৬','৭','৮','৯','০'].map((c) => ({ main: c }))
      : lang === 'ar'
      ? ['١','٢','٣','٤','٥','٦','٧','٨','٩','٠'].map((c) => ({ main: c }))
      : ['1','2','3','4','5','6','7','8','9','0'].map((c) => ({ main: c }));

  const rows: KeyDef[][] = [];
  if (showNumRow) rows.push(numRow);

  if (lang === 'en') {
    const r1: KeyDef[] = [
      { main: 'q', hint: '1', longOptions: ['1','%'] },
      { main: 'w', hint: '2', longOptions: ['2'] },
      { main: 'e', hint: '3', longOptions: ['3','é','è'] },
      { main: 'r', hint: '4', longOptions: ['4'] },
      { main: 't', hint: '5', longOptions: ['5'] },
      { main: 'y', hint: '6', longOptions: ['6'] },
      { main: 'u', hint: '7', longOptions: ['7','ú'] },
      { main: 'i', hint: '8', longOptions: ['8','í'] },
      { main: 'o', hint: '9', longOptions: ['9','ó'] },
      { main: 'p', hint: '0', longOptions: ['0'] },
    ];
    // Clean C/V/X/A/Z keycaps (zero badge clutter), shortcuts kept on long-press!
    const r2: KeyDef[] = [
      { main: 'a', longOptions: ['Select All','@','à'], shortcut: 'all' },
      { main: 's', longOptions: ['#','ß','$'] },
      { main: 'd', longOptions: ['৳','$','€','£'] },
      { main: 'f', longOptions: ['-','_'] },
      { main: 'g', longOptions: ['&'] },
      { main: 'h', longOptions: ['+'] },
      { main: 'j', longOptions: ['*'] },
      { main: 'k', longOptions: ['(','<'] },
      { main: 'l', longOptions: [')','>'] },
    ];
    const r3: KeyDef[] = [
      { main: 'SHIFT', action: 'shift', weight: 1.45 },
      { main: 'z', longOptions: ['Undo','~'], shortcut: 'undo' },
      { main: 'x', longOptions: ['Cut','"'], shortcut: 'cut' },
      { main: 'c', longOptions: ['Copy','ç',"'"], shortcut: 'copy' },
      { main: 'v', longOptions: ['Paste','/'], shortcut: 'paste' },
      { main: 'b', longOptions: [';',':'] },
      { main: 'n', longOptions: ['!','ñ'] },
      { main: 'm', longOptions: ['?','…'] },
      { main: 'BACK', action: 'back', weight: 1.45 },
    ];
    rows.push(
      r1.map((k) => ({ ...k, main: shifted ? k.main.toUpperCase() : k.main })),
      r2.map((k) => ({ ...k, main: shifted ? k.main.toUpperCase() : k.main })),
      r3.map((k) => (k.action ? k : { ...k, main: shifted ? k.main.toUpperCase() : k.main }))
    );
  } else if (lang === 'bn') {
    const bn = (m: string, s: string, opts?: string[]): KeyDef => ({
      main: shifted ? s : m,
      hint: shifted ? undefined : s,
      longOptions: opts ?? [s],
    });
    rows.push(
      [
        bn('দ','ধ',['ধ','দ্ধ','দ্ব','১']), bn('ূ','ঊ',['ঊ','২']), bn('ী','ঈ',['ঈ','৩']),
        bn('র','ড়',['ড়','্র','র্','৪']), bn('ট','ঠ',['ঠ','৫']), bn('এ','ঐ',['ঐ','৬']),
        bn('ু','উ',['উ','৭']), bn('ি','ই',['ই','৮']), bn('ও','ঔ',['ঔ','৯']),
        bn('প','ফ',['ফ','০']), bn('ে','ৈ',['ৈ','৳']), bn('ো','ৌ',['ৌ','ঁ']),
      ],
      [
        bn('া','অ',['অ','আ','ঃ']), bn('স','ষ',['ষ','শ','স্ত']), bn('ড','ঢ',['ঢ','ড়']),
        bn('ত','থ',['থ','ৎ','ত্ত']), bn('গ','ঘ',['ঘ','জ্ঞ']), bn('হ','ঃ',['ঃ','হৃ']),
        bn('জ','ঝ',['ঝ','জ্ঞ']), bn('ক','খ',['খ','ক্ষ','ক্র']), bn('ল','ং',['ং','ল্প']),
      ],
      [
        { main: 'SHIFT', action: 'shift', weight: 1.35 },
        bn('য়','্য',['্য','য']), bn('শ','ঢ়',['ঢ়','শ্র']), bn('চ','ছ',['ছ','চ্ছ']),
        bn('আ','ঋ',['ঋ','ৃ']), bn('ব','ভ',['ভ','্ব']), bn('ন','ণ',['ণ','ন্ত']),
        bn('ম','ঙ',['ঙ','্ম']), bn('ৃ','ঁ',['ঁ','<','>']), bn('্','ৎ',['ৎ','্']),
        { main: 'BACK', action: 'back', weight: 1.35 },
      ]
    );
  } else {
    const ar = (m: string, s: string, opts?: string[]): KeyDef => ({
      main: shifted ? s : m,
      hint: shifted ? undefined : s,
      longOptions: opts ?? [s],
    });
    rows.push(
      [ar('ض','َ'), ar('ص','ُ'), ar('ث','ِ'), ar('ق','ّ'), ar('ف','إ'), ar('غ','أ'), ar('ع','÷'), ar('ه','×',['ة','ھ']), ar('خ','؛'), ar('ح','<'), ar('ج','>')],
      [ar('ش','ِ'), ar('س','ٍ'), ar('ي',']',['ى','ئ']), ar('ب','['), ar('ل','لأ',['لا','لأ','لإ','لآ']), ar('ا','أ',['أ','إ','آ','ء']), ar('ت','ـ',['ة']), ar('ن','،'), ar('م','/'), ar('ك',':'), ar('ط','"',['ظ'])],
      [
        { main: 'SHIFT', action: 'shift', weight: 1.35 },
        ar('ئ','~'), ar('ء','ْ'), ar('ؤ','}'), ar('ر','{',['ز','ذ']), ar('لا','لآ'),
        ar('ى','آ'), ar('ة','’'), ar('و',','), ar('ز','.'), ar('ظ','؟'),
        { main: 'BACK', action: 'back', weight: 1.35 },
      ]
    );
  }

  // Clean Gboard bottom row (NO Globe icon!)
  rows.push([
    { main: lang === 'bn' ? '?১২৩' : lang === 'ar' ? '?١٢٣' : '?123', action: 'sym1', weight: 1.35 },
    { main: 'EMOJI', action: 'emoji', weight: 0.95 },
    { main: lang === 'ar' ? '،' : ',', weight: 0.85 },
    { main: LANG_LABEL[lang], action: 'space', weight: 4.1 },
    { main: lang === 'bn' ? '।' : '.', weight: 0.85 },
    { main: 'ENTER', action: 'enter', weight: 1.45 },
  ]);
  return rows;
}

function getSymbolRows(lang: Lang, page: Page): KeyDef[][] {
  const alphaLabel = lang === 'bn' ? 'কখগ' : lang === 'ar' ? 'أبج' : 'ABC';
  if (page === 'numpad') {
    return [
      [{ main: '1' }, { main: '2' }, { main: '3' }, { main: '-' }],
      [{ main: '4' }, { main: '5' }, { main: '6' }, { main: ',' }],
      [{ main: '7' }, { main: '8' }, { main: '9' }, { main: 'BACK', action: 'back' }],
      [{ main: alphaLabel, action: 'alpha' }, { main: '0' }, { main: '.' }, { main: 'ENTER', action: 'enter' }],
    ];
  }
  const numRow = ['1','2','3','4','5','6','7','8','9','0'].map((c) => ({ main: c }));
  if (page === 'sym2') {
    return [
      ['~','`','|','•','√','π','÷','×','¶','∆'].map((c) => ({ main: c })),
      ['£','¢','€','¥','^','°','=','{','}','\\'].map((c) => ({ main: c })),
      [{ main: '?123', action: 'sym1', weight: 1.4 }, ...['%','©','®','™','✓','[',']'].map((c) => ({ main: c })), { main: 'BACK', action: 'back', weight: 1.4 }],
      [{ main: alphaLabel, action: 'alpha', weight: 1.4 }, { main: '<' }, { main: '12/34', action: 'numpad', weight: 1 }, { main: LANG_LABEL[lang], action: 'space', weight: 3.8 }, { main: '>' }, { main: 'ENTER', action: 'enter', weight: 1.4 }],
    ];
  }
  return [
    numRow,
    ['@','#','$','_','&','-','+','(',')','/'].map((c) => ({ main: c })),
    [{ main: '=\\<', action: 'sym2', weight: 1.4 }, ...['*','"',"'",':',';','!','?'].map((c) => ({ main: c })), { main: 'BACK', action: 'back', weight: 1.4 }],
    [{ main: alphaLabel, action: 'alpha', weight: 1.4 }, { main: ',' }, { main: '12/34', action: 'numpad', weight: 1 }, { main: LANG_LABEL[lang], action: 'space', weight: 3.8 }, { main: lang === 'bn' ? '।' : '.' }, { main: 'ENTER', action: 'enter', weight: 1.4 }],
  ];
}

interface KeyboardPreviewPanelProps {
  onClose: () => void;
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const KeyboardPreviewPanel: React.FC<KeyboardPreviewPanelProps> = ({
  onClose,
  isBangla,
  onShowToast,
}) => {
  const [text, setText] = useState(
    isBangla ? 'মাই কিবোর্ড প্রিভিউ — লিখে দেখুন!' : 'My Keyboard preview — try typing!'
  );
  const [history, setHistory] = useState<string[]>([]);
  const [lang, setLang] = useState<Lang>('en');
  const [page, setPage] = useState<Page>('alpha');
  const [shifted, setShifted] = useState(false);
  const [showNumRow, setShowNumRow] = useState(true);
  const [layoutMode, setLayoutMode] = useState<LayoutMode>('normal');
  const [panelMode, setPanelMode] = useState<PanelMode>('keys');
  const [themeId, setThemeId] = useState('dark');
  const [heightPct, setHeightPct] = useState(100);
  const [emojiCat, setEmojiCat] = useState(0);
  const [kitchenA, setKitchenA] = useState('😂');
  const [kitchenB, setKitchenB] = useState('🔥');
  const [clips, setClips] = useState<{ id: string; text: string; pinned: boolean }[]>([
    { id: 'c1', text: 'Assalamu Alaikum! How are you?', pinned: true },
    { id: 'c2', text: 'আমি ভালো আছি, ধন্যবাদ।', pinned: false },
  ]);
  const [popup, setPopup] = useState<{ options: string[]; selected: number; key: KeyDef } | null>(null);
  const [floatPos, setFloatPos] = useState({ x: 0, y: 0 });
  const dragStartRef = useRef<{ mx: number; my: number; ox: number; oy: number } | null>(null);
  const spaceStartRef = useRef<number | null>(null);
  const holdTimerRef = useRef<number | null>(null);
  const holdStartXRef = useRef<number>(0);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const theme = useMemo(() => THEMES.find((t) => t.id === themeId) ?? THEMES[0], [themeId]);
  const rows = useMemo(
    () => (page === 'alpha' ? getAlphaRows(lang, shifted, showNumRow) : getSymbolRows(lang, page)),
    [lang, page, shifted, showNumRow]
  );

  const pushHistory = () => setHistory((h) => [...h.slice(-15), text]);

  const insertText = (val: string) => {
    const el = textareaRef.current;
    pushHistory();
    if (!el) {
      setText((t) => t + val);
      return;
    }
    const start = el.selectionStart ?? text.length;
    const end = el.selectionEnd ?? text.length;
    const next = text.slice(0, start) + val + text.slice(end);
    setText(next);
    requestAnimationFrame(() => {
      el.focus();
      el.setSelectionRange(start + val.length, start + val.length);
    });
  };

  const handleShortcut = (kind: 'copy' | 'paste' | 'cut' | 'all' | 'undo') => {
    const el = textareaRef.current;
    if (kind === 'all') {
      el?.focus();
      el?.select();
      onShowToast(isBangla ? 'সব সিলেক্ট করা হয়েছে' : 'Selected all');
      return;
    }
    if (kind === 'undo') {
      if (history.length > 0) {
        setText(history[history.length - 1]);
        setHistory((h) => h.slice(0, -1));
        onShowToast('Undo');
      }
      return;
    }
    const start = el?.selectionStart ?? 0;
    const end = el?.selectionEnd ?? 0;
    if (kind === 'copy' || kind === 'cut') {
      const sel = end > start ? text.slice(start, end) : text;
      if (sel) {
        navigator.clipboard?.writeText(sel).catch(() => undefined);
        setClips((c) => [{ id: String(Date.now()), text: sel, pinned: false }, ...c.slice(0, 12)]);
        if (kind === 'cut' && end > start) {
          pushHistory();
          setText(text.slice(0, start) + text.slice(end));
        }
        onShowToast(kind === 'copy' ? (isBangla ? 'কপি হয়েছে' : 'Copied') : isBangla ? 'কাট হয়েছে' : 'Cut');
      }
      return;
    }
    if (kind === 'paste') {
      const fallback = clips[0]?.text ?? '';
      if (fallback) {
        insertText(fallback);
        onShowToast(isBangla ? 'পেস্ট হয়েছে' : 'Pasted');
      }
    }
  };

  const cycleLang = (dir: 1 | -1) => {
    const idx = LANG_ORDER.indexOf(lang);
    const next = LANG_ORDER[(idx + dir + LANG_ORDER.length) % LANG_ORDER.length];
    setLang(next);
    setPage('alpha');
    setShifted(false);
    onShowToast(LANG_LABEL[next]);
  };

  const handleKeyPress = (k: KeyDef) => {
    if (k.action === 'shift') {
      setShifted((s) => !s);
      return;
    }
    if (k.action === 'back') {
      const el = textareaRef.current;
      pushHistory();
      if (el && el.selectionStart !== null && el.selectionEnd !== null) {
        const s = el.selectionStart;
        const e = el.selectionEnd;
        if (e > s) {
          setText(text.slice(0, s) + text.slice(e));
          requestAnimationFrame(() => { el.focus(); el.setSelectionRange(s, s); });
          return;
        }
        if (s > 0) {
          setText(text.slice(0, s - 1) + text.slice(e));
          requestAnimationFrame(() => { el.focus(); el.setSelectionRange(s - 1, s - 1); });
          return;
        }
      }
      setText((t) => t.slice(0, -1));
      return;
    }
    if (k.action === 'sym1') { setPage('sym1'); return; }
    if (k.action === 'sym2') { setPage('sym2'); return; }
    if (k.action === 'alpha') { setPage('alpha'); return; }
    if (k.action === 'numpad') { setPage('numpad'); return; }
    if (k.action === 'emoji') { setPanelMode(panelMode === 'emoji' ? 'keys' : 'emoji'); return; }
    if (k.action === 'space') { insertText(' '); return; }
    if (k.action === 'enter') { insertText('\n'); return; }
    insertText(k.main);
    if (shifted && page === 'alpha') setShifted(false);
  };

  const moveCursor = (delta: number) => {
    const el = textareaRef.current;
    if (!el) return;
    el.focus();
    const pos = Math.max(0, Math.min(text.length, (el.selectionStart ?? text.length) + delta));
    el.setSelectionRange(pos, pos);
  };

  const gstaticKitchenUrl = `https://www.gstatic.com/android/keyboard/emojikitchen/20201001/${emojiCodepoint(kitchenA)}/${emojiCodepoint(kitchenA)}_${emojiCodepoint(kitchenB)}.png`;
  const [kitchenSrc, setKitchenSrc] = useState<'gstatic' | 'fallback'>('gstatic');

  const keyHeight = Math.round(38 * (heightPct / 100));

  const renderKeyCap = (k: KeyDef, idx: number) => {
    const isSpecial = !!k.action && k.action !== 'space';
    const isEnter = k.action === 'enter';
    const bg = isEnter ? theme.accent : isSpecial ? theme.keySpecial : theme.keyBg;
    const fg = isEnter ? theme.accentText : theme.text;

    const clearHold = () => {
      if (holdTimerRef.current) {
        window.clearTimeout(holdTimerRef.current);
        holdTimerRef.current = null;
      }
    };

    const onPointerDown = (e: React.PointerEvent) => {
      if (k.action === 'space') {
        spaceStartRef.current = e.clientX;
        return;
      }
      if (k.longOptions && k.longOptions.length > 0) {
        holdStartXRef.current = e.clientX;
        clearHold();
        holdTimerRef.current = window.setTimeout(() => {
          setPopup({ options: k.longOptions!, selected: 0, key: k });
        }, 280);
      }
    };

    const onPointerMove = (e: React.PointerEvent) => {
      if (popup && popup.key === k) {
        const idxSel = Math.max(0, Math.min(popup.options.length - 1, Math.round((e.clientX - holdStartXRef.current) / 42)));
        if (idxSel !== popup.selected) setPopup({ ...popup, selected: idxSel });
      }
    };

    const onPointerUp = (e: React.PointerEvent) => {
      if (k.action === 'space' && spaceStartRef.current !== null) {
        const dx = e.clientX - spaceStartRef.current;
        spaceStartRef.current = null;
        if (Math.abs(dx) > 36) {
          cycleLang(dx > 0 ? 1 : -1);
          return;
        }
        handleKeyPress(k);
        return;
      }
      clearHold();
      if (popup && popup.key === k) {
        const picked = popup.options[popup.selected];
        setPopup(null);
        if (picked === 'Copy') handleShortcut('copy');
        else if (picked === 'Paste') handleShortcut('paste');
        else if (picked === 'Cut') handleShortcut('cut');
        else if (picked === 'Select All') handleShortcut('all');
        else if (picked === 'Undo') handleShortcut('undo');
        else insertText(picked);
        return;
      }
      handleKeyPress(k);
    };

    return (
      <button
        key={`${k.main}-${idx}`}
        type="button"
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerUp}
        onPointerCancel={() => { clearHold(); setPopup(null); }}
        onContextMenu={(e) => e.preventDefault()}
        style={{
          flex: k.weight ?? 1,
          height: `${Math.max(30, keyHeight)}px`,
          backgroundColor: bg,
          color: fg,
        }}
        className="relative rounded-lg flex items-center justify-center font-medium text-[15px] select-none touch-none active:scale-95 transition-transform shadow-sm cursor-pointer"
      >
        {k.hint && (
          <span
            style={{ color: theme.hint }}
            className="absolute top-0.5 right-1 text-[9px] leading-none font-semibold"
          >
            {k.hint}
          </span>
        )}
        {k.action === 'shift' ? (
          <ArrowUpFromDot className={`w-4 h-4 ${shifted ? 'stroke-[2.7]' : ''}`} />
        ) : k.action === 'back' ? (
          <Delete className="w-4 h-4" />
        ) : k.action === 'emoji' ? (
          <Smile className="w-4 h-4" />
        ) : k.action === 'enter' ? (
          <CornerDownLeft className="w-4 h-4" />
        ) : (
          <span className={k.action === 'space' ? 'text-[12px] opacity-85' : k.action === 'numpad' ? 'text-[10px] leading-tight font-bold' : k.action === 'sym1' || k.action === 'sym2' || k.action === 'alpha' ? 'text-[12px] font-bold' : ''}>
            {k.main}
          </span>
        )}
      </button>
    );
  };

  const keyboardCard = (
    <div
      style={{
        backgroundColor: theme.bg,
        borderColor: layoutMode === 'floating' ? '#2DD4BF' : theme.border,
        transform: layoutMode === 'floating' ? `translate(${floatPos.x}px, ${floatPos.y}px)` : undefined,
      }}
      className={`relative border shadow-2xl overflow-hidden transition-shadow ${
        layoutMode === 'floating'
          ? 'w-[92%] max-w-[360px] rounded-2xl border-2 mx-auto'
          : 'w-full rounded-t-2xl'
      }`}
    >
      {/* Long-press drag-to-select popup */}
      {popup && (
        <div className="absolute inset-x-3 top-2 z-30 flex justify-center pointer-events-none">
          <div className="flex items-center gap-1 bg-slate-900 text-white border border-teal-400/60 rounded-xl p-1 shadow-2xl">
            {popup.options.map((opt, idx) => (
              <span
                key={opt}
                className={`px-2.5 py-1 rounded-lg text-xs font-bold ${
                  idx === popup.selected ? 'bg-teal-400 text-slate-950' : 'text-slate-100'
                }`}
              >
                {opt}
              </span>
            ))}
          </div>
        </div>
      )}

      {/* Clean Gboard Toolbar (NO G search button, NO Globe!) */}
      <div
        style={{ backgroundColor: theme.bg, color: theme.text }}
        className="flex items-center justify-between px-2 py-1.5"
      >
        <button
          type="button"
          onClick={() => setPanelMode(panelMode === 'tools' ? 'keys' : 'tools')}
          style={{ backgroundColor: panelMode === 'tools' ? theme.accent : 'transparent', color: panelMode === 'tools' ? theme.accentText : theme.text }}
          className="w-9 h-9 rounded-full flex items-center justify-center cursor-pointer"
          aria-label="Tools"
        >
          <LayoutGrid className="w-4 h-4" />
        </button>

        <div className="flex-1 flex items-center justify-center gap-1.5 overflow-x-auto px-2">
          {(['en', 'bn', 'ar'] as Lang[]).map((l) => (
            <button
              key={l}
              type="button"
              onClick={() => { setLang(l); setPage('alpha'); setPanelMode('keys'); }}
              style={{
                backgroundColor: lang === l ? theme.keyBg : 'transparent',
                color: lang === l ? theme.accent : theme.hint,
              }}
              className="px-2.5 py-1 rounded-full text-[11px] font-bold cursor-pointer whitespace-nowrap"
            >
              {LANG_LABEL[l]}
            </button>
          ))}
        </div>

        <button
          type="button"
          onClick={() => onShowToast(isBangla ? 'ভয়েস টাইপিং মূল অ্যান্ড্রয়েড অ্যাপে চালু হবে' : 'Voice typing runs natively in the Android APK')}
          className="w-9 h-9 rounded-full flex items-center justify-center cursor-pointer"
          aria-label="Voice"
        >
          <Mic className="w-4 h-4" />
        </button>
      </div>

      {/* Panel Body */}
      <div className={`px-1.5 ${layoutMode === 'floating' ? 'pb-1.5' : 'pb-6'}`} style={{ backgroundColor: theme.bg }}>
        {panelMode === 'keys' && (
          <div className={`flex ${layoutMode === 'left' ? 'flex-row' : layoutMode === 'right' ? 'flex-row-reverse' : 'flex-col'} gap-1.5`}>
            {(layoutMode === 'left' || layoutMode === 'right') && (
              <div className="w-10 flex flex-col items-center justify-center gap-2" style={{ color: theme.text }}>
                <button type="button" onClick={() => setLayoutMode('normal')} className="p-2 rounded-lg cursor-pointer" style={{ backgroundColor: theme.keyBg }} title="Expand">
                  <Maximize2 className="w-3.5 h-3.5" />
                </button>
                <button type="button" onClick={() => setLayoutMode(layoutMode === 'left' ? 'right' : 'left')} className="p-2 rounded-lg cursor-pointer" style={{ backgroundColor: theme.keyBg }} title="Flip">
                  {layoutMode === 'left' ? <ArrowRight className="w-3.5 h-3.5" /> : <ArrowLeft className="w-3.5 h-3.5" />}
                </button>
              </div>
            )}
            <div className="flex-1 space-y-1.5">
              {rows.map((row, rIdx) => {
                if (layoutMode === 'split' && rIdx < rows.length - 1) {
                  const mid = Math.ceil(row.length / 2);
                  return (
                    <div key={rIdx} className="flex items-center gap-1">
                      <div className="flex-1 flex gap-1">{row.slice(0, mid).map(renderKeyCap)}</div>
                      <div className="w-7 shrink-0" />
                      <div className="flex-1 flex gap-1">{row.slice(mid).map((k, i) => renderKeyCap(k, i + mid))}</div>
                    </div>
                  );
                }
                return (
                  <div key={rIdx} className="flex gap-1">
                    {row.map(renderKeyCap)}
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {panelMode === 'tools' && (
          <div className="grid grid-cols-4 gap-2 p-2">
            {[
              { id: 'theme', label: isBangla ? 'থিম' : 'Theme', icon: Palette, run: () => setPanelMode('theme') },
              { id: 'edit', label: isBangla ? 'টেক্সট এডিট' : 'Text edit', icon: Type, run: () => setPanelMode('edit') },
              { id: 'resize', label: isBangla ? 'রিসাইজ' : 'Resize', icon: Maximize2, run: () => setPanelMode('resize') },
              { id: 'onehand', label: isBangla ? 'এক হাত' : 'One-hand', icon: ArrowLeft, run: () => { setLayoutMode(layoutMode === 'left' ? 'right' : layoutMode === 'right' ? 'normal' : 'left'); setPanelMode('keys'); } },
              { id: 'floating', label: isBangla ? 'ফ্লোটিং' : 'Floating', icon: Move, run: () => { setLayoutMode(layoutMode === 'floating' ? 'normal' : 'floating'); setFloatPos({ x: 0, y: 0 }); setPanelMode('keys'); } },
              { id: 'kitchen', label: 'Kitchen', icon: Sparkles, run: () => setPanelMode('kitchen') },
              { id: 'split', label: isBangla ? 'স্প্লিট' : 'Split', icon: Columns2, run: () => { setLayoutMode(layoutMode === 'split' ? 'normal' : 'split'); setPanelMode('keys'); } },
              { id: 'clip', label: isBangla ? 'ক্লিপবোর্ড' : 'Clipboard', icon: Clipboard, run: () => setPanelMode('clipboard') },
            ].map((item) => {
              const Icon = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={item.run}
                  style={{ backgroundColor: theme.keyBg, color: theme.text }}
                  className="rounded-xl py-3 flex flex-col items-center gap-1.5 text-[11px] font-semibold cursor-pointer active:scale-95"
                >
                  <Icon className="w-5 h-5" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        )}

        {(panelMode === 'emoji' || panelMode === 'gif' || panelMode === 'kitchen') && (
          <div className="space-y-2 p-1">
            <div className="flex items-center justify-between gap-1 px-1">
              <div className="flex gap-1">
                {(['emoji', 'gif', 'kitchen'] as const).map((tab) => (
                  <button
                    key={tab}
                    type="button"
                    onClick={() => setPanelMode(tab)}
                    style={{
                      backgroundColor: panelMode === tab ? theme.accent : theme.keyBg,
                      color: panelMode === tab ? theme.accentText : theme.text,
                    }}
                    className="px-3 py-1 rounded-full text-[11px] font-bold uppercase cursor-pointer"
                  >
                    {tab === 'kitchen' ? 'Kitchen' : tab === 'gif' ? 'GIF' : 'Emoji'}
                  </button>
                ))}
              </div>
              <button type="button" onClick={() => setPanelMode('keys')} style={{ color: theme.text }} className="p-1.5 cursor-pointer">
                <X className="w-4 h-4" />
              </button>
            </div>

            {panelMode === 'emoji' && (
              <>
                <div className="flex gap-1.5 px-1">
                  {EMOJI_GROUPS.map((g, i) => (
                    <button
                      key={g.title}
                      type="button"
                      onClick={() => setEmojiCat(i)}
                      style={{ color: emojiCat === i ? theme.accent : theme.hint }}
                      className="text-[11px] font-bold px-2 py-0.5 cursor-pointer"
                    >
                      {g.title}
                    </button>
                  ))}
                </div>
                <div className="grid grid-cols-8 gap-1 max-h-44 overflow-y-auto px-1">
                  {EMOJI_GROUPS[emojiCat].list.map((em) => (
                    <button key={em} type="button" onClick={() => insertText(em)} className="text-xl py-1 rounded-lg hover:bg-white/10 cursor-pointer">
                      {em}
                    </button>
                  ))}
                </div>
              </>
            )}

            {panelMode === 'gif' && (
              <div className="grid grid-cols-4 gap-1.5 max-h-44 overflow-y-auto px-1">
                {GIF_LIST.map((name) => (
                  <button
                    key={name}
                    type="button"
                    onClick={() => onShowToast(`GIF: ${name}.gif`)}
                    className="rounded-xl overflow-hidden bg-black/40 cursor-pointer hover:ring-2 hover:ring-teal-400"
                  >
                    <img src={`/gifs/${name}.gif`} alt={name} className="w-full h-14 object-cover" loading="lazy" />
                  </button>
                ))}
              </div>
            )}

            {panelMode === 'kitchen' && (
              <div className="space-y-2 px-1">
                <div className="flex items-center justify-center gap-3 py-1">
                  <span className="text-2xl">{kitchenA}</span>
                  <span style={{ color: theme.hint }} className="font-bold">+</span>
                  <span className="text-2xl">{kitchenB}</span>
                  <span style={{ color: theme.hint }} className="font-bold">=</span>
                  <div className="w-16 h-16 rounded-2xl flex items-center justify-center" style={{ backgroundColor: theme.keyBg }}>
                    {kitchenSrc === 'gstatic' ? (
                      <img
                        src={gstaticKitchenUrl}
                        alt="Emoji Kitchen"
                        onError={() => setKitchenSrc('fallback')}
                        className="w-14 h-14 object-contain"
                      />
                    ) : (
                      <div className="flex items-center text-2xl">
                        <span>{kitchenA}</span>
                        <span className="-ml-2">{kitchenB}</span>
                      </div>
                    )}
                  </div>
                </div>
                <div className="flex flex-wrap gap-1 justify-center">
                  {KITCHEN_BASES.map((e) => (
                    <button
                      key={`a-${e}`}
                      type="button"
                      onClick={() => { setKitchenA(e); setKitchenSrc('gstatic'); }}
                      style={{ backgroundColor: kitchenA === e ? theme.accent : theme.keyBg }}
                      className="w-8 h-8 rounded-lg text-lg flex items-center justify-center cursor-pointer"
                    >
                      {e}
                    </button>
                  ))}
                </div>
                <div className="flex flex-wrap gap-1 justify-center">
                  {KITCHEN_BASES.slice(0, 8).map((e) => (
                    <button
                      key={`b-${e}`}
                      type="button"
                      onClick={() => { setKitchenB(e); setKitchenSrc('gstatic'); }}
                      style={{ backgroundColor: kitchenB === e ? theme.accent : theme.keyBg }}
                      className="w-8 h-8 rounded-lg text-lg flex items-center justify-center cursor-pointer"
                    >
                      {e}
                    </button>
                  ))}
                </div>
                <p className="text-[10px] text-center opacity-70" style={{ color: theme.hint }}>
                  Google Emoji Kitchen
                </p>
              </div>
            )}
          </div>
        )}

        {panelMode === 'clipboard' && (
          <div className="space-y-1.5 max-h-48 overflow-y-auto p-1">
            {clips.map((c) => (
              <div key={c.id} style={{ backgroundColor: theme.keyBg, color: theme.text }} className="rounded-xl px-3 py-2 flex items-center justify-between gap-2">
                <button type="button" onClick={() => insertText(c.text)} className="text-left text-xs truncate flex-1 cursor-pointer">
                  {c.text}
                </button>
                <button
                  type="button"
                  onClick={() => setClips((list) => list.map((x) => x.id === c.id ? { ...x, pinned: !x.pinned } : x))}
                  style={{ color: c.pinned ? theme.accent : theme.hint }}
                  className="p-1 cursor-pointer"
                  aria-label="Pin"
                >
                  <Pin className="w-3.5 h-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setClips((list) => list.filter((x) => x.id !== c.id))}
                  style={{ color: theme.hint }}
                  className="p-1 cursor-pointer"
                  aria-label="Delete"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>
        )}

        {panelMode === 'edit' && (
          <div className="grid grid-cols-4 gap-1.5 p-2">
            {[
              { label: 'Select All', icon: Type, run: () => handleShortcut('all') },
              { label: 'Up', icon: ArrowUp, run: () => moveCursor(-12) },
              { label: 'Copy', icon: Copy, run: () => handleShortcut('copy') },
              { label: 'Cut', icon: Scissors, run: () => handleShortcut('cut') },
              { label: 'Left', icon: ArrowLeft, run: () => moveCursor(-1) },
              { label: 'Down', icon: ArrowDown, run: () => moveCursor(12) },
              { label: 'Right', icon: ArrowRight, run: () => moveCursor(1) },
              { label: 'Undo', icon: RotateCcw, run: () => handleShortcut('undo') },
            ].map((b) => {
              const Icon = b.icon;
              return (
                <button
                  key={b.label}
                  type="button"
                  onClick={b.run}
                  style={{ backgroundColor: theme.keyBg, color: theme.text }}
                  className="rounded-xl py-2.5 flex flex-col items-center gap-1 text-[10px] font-bold cursor-pointer"
                >
                  <Icon className="w-4 h-4" />
                  <span>{b.label}</span>
                </button>
              );
            })}
          </div>
        )}

        {panelMode === 'resize' && (
          <div className="p-4 space-y-3" style={{ color: theme.text }}>
            <div className="flex items-center justify-between text-xs font-bold">
              <span>{isBangla ? 'কিবোর্ড উচ্চতা' : 'Keyboard height'}</span>
              <span style={{ color: theme.accent }}>{heightPct}%</span>
            </div>
            <input
              type="range"
              min={75}
              max={130}
              value={heightPct}
              onChange={(e) => setHeightPct(Number(e.target.value))}
              className="w-full accent-teal-400"
            />
            <div className="flex items-center justify-between">
              <label className="flex items-center gap-2 text-xs font-semibold cursor-pointer">
                <input type="checkbox" checked={showNumRow} onChange={(e) => setShowNumRow(e.target.checked)} />
                {isBangla ? 'নাম্বার রো দেখান' : 'Show number row'}
              </label>
              <button type="button" onClick={() => setPanelMode('keys')} style={{ backgroundColor: theme.accent, color: theme.accentText }} className="px-3 py-1 rounded-lg text-xs font-bold cursor-pointer">
                Done
              </button>
            </div>
          </div>
        )}

        {panelMode === 'theme' && (
          <div className="grid grid-cols-3 gap-2 p-2">
            {THEMES.map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => { setThemeId(t.id); setPanelMode('keys'); }}
                style={{ backgroundColor: t.bg, borderColor: themeId === t.id ? t.accent : t.border, color: t.text }}
                className="rounded-xl border-2 py-2.5 text-xs font-bold cursor-pointer"
              >
                {t.label}
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Floating Drag Pill */}
      {layoutMode === 'floating' && (
        <div
          onPointerDown={(e) => {
            (e.currentTarget as HTMLDivElement).setPointerCapture(e.pointerId);
            dragStartRef.current = { mx: e.clientX, my: e.clientY, ox: floatPos.x, oy: floatPos.y };
          }}
          onPointerMove={(e) => {
            if (!dragStartRef.current) return;
            setFloatPos({
              x: dragStartRef.current.ox + (e.clientX - dragStartRef.current.mx),
              y: Math.max(-240, Math.min(20, dragStartRef.current.oy + (e.clientY - dragStartRef.current.my))),
            });
          }}
          onPointerUp={() => { dragStartRef.current = null; }}
          className="flex items-center justify-center py-1.5 cursor-grab active:cursor-grabbing touch-none select-none"
          style={{ backgroundColor: theme.bg }}
        >
          <span
            style={{ backgroundColor: theme.keyBg, color: theme.text, borderColor: '#2DD4BF' }}
            className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border text-[10px] font-bold"
          >
            <GripHorizontal className="w-3.5 h-3.5 text-teal-400" />
            {isBangla ? 'ড্র্যাগ করে সরান' : 'Drag to move'}
          </span>
        </div>
      )}
    </div>
  );

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
      <header className="flex items-center justify-between gap-3 mb-4">
        <div className="flex items-center gap-3 min-w-0">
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
              {isBangla ? 'মাই কিবোর্ড' : 'My Keyboard'}
            </h1>
            <p className="text-[11px] app-muted truncate">
              {isBangla ? 'ইংরেজি · বাংলা প্রভাত · আরবি লাইভ প্রিভিউ' : 'English · Bangla Probhat · Arabic live preview'}
            </p>
          </div>
        </div>
      </header>

      {/* Live typing sandbox */}
      <div className="rounded-3xl app-card border p-3.5 mb-4 soft-3d-card space-y-2">
        <textarea
          ref={textareaRef}
          value={text}
          onChange={(e) => setText(e.target.value)}
          dir={lang === 'ar' ? 'rtl' : 'ltr'}
          rows={3}
          className="w-full rounded-2xl app-surface-bg border border-[var(--app-border)] p-3 text-sm leading-relaxed focus:outline-none focus:border-teal-400 resize-none"
          placeholder={isBangla ? 'নিচের কিবোর্ডে টাইপ করুন...' : 'Type with the keyboard below...'}
        />
        <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] app-muted">
          <span>
            {isBangla
              ? 'টিপস: C/V/X/A/Z চেপে ধরে স্লাইড করুন · স্পেসবারে সোয়াইপ করে ভাষা বদলান'
              : 'Tip: Hold & slide C/V/X/A/Z for shortcuts · Swipe Space to switch language'}
          </span>
          <button type="button" onClick={() => setText('')} className="font-bold app-accent-text cursor-pointer">
            {isBangla ? 'ক্লিয়ার' : 'Clear'}
          </button>
        </div>
      </div>

      {/* Live Keyboard Container */}
      <div className="rounded-3xl bg-slate-950/30 border border-[var(--app-border)] pt-6 overflow-visible min-h-[280px] flex flex-col justify-end">
        {keyboardCard}
      </div>
    </div>
  );
};
