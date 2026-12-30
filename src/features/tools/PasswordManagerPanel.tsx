import React, { useMemo, useState } from 'react';
import {
  Copy,
  Eye,
  EyeOff,
  KeyRound,
  Lock,
  Plus,
  RefreshCw,
  Trash2,
} from 'lucide-react';

interface SavedCredential {
  id: string;
  site: string;
  username: string;
  password: string;
  category: string;
  createdAt: number;
}

const STORAGE_KEY = 'myhelper_pwd_manager_v1';

function loadSaved(): SavedCredential[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as SavedCredential[]) : [];
  } catch {
    return [];
  }
}

function generateStrongPassword(len: number, upper: boolean, nums: boolean, syms: boolean): string {
  let pool = 'abcdefghijklmnopqrstuvwxyz';
  if (upper) pool += 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
  if (nums) pool += '0123456789';
  if (syms) pool += '!@#$%^&*()-_=+[]{}';
  const arr = new Uint32Array(len);
  crypto.getRandomValues(arr);
  return Array.from(arr, (n) => pool[n % pool.length]).join('');
}

interface PasswordManagerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const PasswordManagerPanel: React.FC<PasswordManagerPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [length, setLength] = useState(16);
  const [useUpper, setUseUpper] = useState(true);
  const [useNums, setUseNums] = useState(true);
  const [useSyms, setUseSyms] = useState(true);
  const [generated, setGenerated] = useState(() => generateStrongPassword(16, true, true, true));

  const [entries, setEntries] = useState<SavedCredential[]>(() => loadSaved());
  const [site, setSite] = useState('');
  const [username, setUsername] = useState('');
  const [pwd, setPwd] = useState('');
  const [category, setCategory] = useState('Social');
  const [revealed, setRevealed] = useState<Record<string, boolean>>({});
  const [search, setSearch] = useState('');

  const strengthLabel = useMemo(() => {
    let score = 0;
    if (generated.length >= 10) score++;
    if (generated.length >= 14) score++;
    if (/[A-Z]/.test(generated)) score++;
    if (/[0-9]/.test(generated)) score++;
    if (/[^A-Za-z0-9]/.test(generated)) score++;
    if (score >= 5) return { text: isBangla ? 'অত্যন্ত শক্তিশালী' : 'Very Strong', color: 'text-emerald-500' };
    if (score >= 3) return { text: isBangla ? 'ভালো' : 'Good', color: 'text-amber-500' };
    return { text: isBangla ? 'দুর্বল' : 'Weak', color: 'text-rose-500' };
  }, [generated, isBangla]);

  const regenerate = (l = length, u = useUpper, n = useNums, s = useSyms) => {
    setGenerated(generateStrongPassword(l, u, n, s));
  };

  const handleSaveEntry = (e: React.FormEvent) => {
    e.preventDefault();
    if (!site.trim() || !pwd.trim()) {
      onShowToast(isBangla ? 'সাইট ও পাসওয়ার্ড লিখুন।' : 'Enter site name and password.');
      return;
    }
    const next: SavedCredential[] = [
      {
        id: `pw_${Date.now()}`,
        site: site.trim(),
        username: username.trim(),
        password: pwd,
        category,
        createdAt: Date.now(),
      },
      ...entries,
    ];
    setEntries(next);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    setSite('');
    setUsername('');
    setPwd('');
    onShowToast(isBangla ? 'পাসওয়ার্ড সেভ হয়েছে!' : 'Credential saved locally!');
  };

  const filtered = entries.filter(
    (e) =>
      !search.trim() ||
      e.site.toLowerCase().includes(search.toLowerCase()) ||
      e.username.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-5">
      {/* Generator Card */}
      <div className="rounded-3xl app-card border p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="text-sm font-extrabold">
            {isBangla ? 'শক্তিশালী পাসওয়ার্ড জেনারেটর' : 'Strong Password Generator'}
          </div>
          <span className={`text-xs font-bold ${strengthLabel.color}`}>{strengthLabel.text}</span>
        </div>

        <div className="flex items-center gap-2 rounded-2xl app-surface-bg border border-[var(--app-border)] px-4 py-3">
          <span className="flex-1 font-mono text-sm font-bold break-all">{generated}</span>
          <button
            type="button"
            onClick={() => regenerate()}
            aria-label="Regenerate"
            className="w-10 h-10 rounded-xl flex items-center justify-center cursor-pointer"
          >
            <RefreshCw className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => {
              navigator.clipboard?.writeText(generated);
              setPwd(generated);
              onShowToast(isBangla ? 'কপি করা হয়েছে!' : 'Copied & filled below!');
            }}
            aria-label="Copy"
            className="w-10 h-10 rounded-xl app-accent-soft flex items-center justify-center cursor-pointer"
          >
            <Copy className="w-4 h-4" />
          </button>
        </div>

        <label className="block text-xs font-semibold space-y-1.5">
          <div className="flex justify-between">
            <span className="app-muted">{isBangla ? 'দৈর্ঘ্য' : 'Length'}</span>
            <span className="tabular-nums font-bold">{length}</span>
          </div>
          <input
            type="range"
            min={8}
            max={32}
            value={length}
            onChange={(e) => {
              const l = Number(e.target.value);
              setLength(l);
              regenerate(l, useUpper, useNums, useSyms);
            }}
            className="w-full accent-[#147D83]"
          />
        </label>

        <div className="flex flex-wrap gap-2">
          {[
            ['ABC', useUpper, () => { const v = !useUpper; setUseUpper(v); regenerate(length, v, useNums, useSyms); }],
            ['123', useNums, () => { const v = !useNums; setUseNums(v); regenerate(length, useUpper, v, useSyms); }],
            ['!@#', useSyms, () => { const v = !useSyms; setUseSyms(v); regenerate(length, useUpper, useNums, v); }],
          ].map(([label, active, fn]) => (
            <button
              key={label as string}
              type="button"
              onClick={fn as () => void}
              className={`min-h-[36px] px-3.5 rounded-xl text-xs font-bold cursor-pointer ${
                active
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-surface-bg border border-[var(--app-border)] app-muted'
              }`}
            >
              {label as string}
            </button>
          ))}
        </div>
      </div>

      {/* Add Credential */}
      <form onSubmit={handleSaveEntry} className="rounded-3xl app-card border p-5 space-y-3">
        <div className="flex items-center gap-2 text-sm font-extrabold">
          <KeyRound className="w-4 h-4" />
          <span>{isBangla ? 'নতুন পাসওয়ার্ড সেভ করুন' : 'Save New Credential'}</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input
            type="text"
            value={site}
            onChange={(e) => setSite(e.target.value)}
            placeholder={isBangla ? 'অ্যাপ/ওয়েবসাইট (যেমন: Facebook)' : 'App / Site (e.g., Gmail)'}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
          />
          <input
            type="text"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            placeholder={isBangla ? 'ইমেইল / ইউজারনেম' : 'Email / Username'}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
          />
          <input
            type="text"
            value={pwd}
            onChange={(e) => setPwd(e.target.value)}
            placeholder={isBangla ? 'পাসওয়ার্ড' : 'Password'}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm font-mono"
          />
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
          >
            <option value="Social">Social</option>
            <option value="Banking">Banking</option>
            <option value="Email">Email</option>
            <option value="Work">Work</option>
            <option value="Other">Other</option>
          </select>
        </div>
        <button
          type="submit"
          className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-1.5 cursor-pointer helper-press"
        >
          <Plus className="w-4 h-4" />
          <span>{isBangla ? 'ডিভাইসে সেভ করুন' : 'Save Locally'}</span>
        </button>
      </form>

      {/* List */}
      <input
        type="text"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder={isBangla ? 'সেভ করা পাসওয়ার্ড খুঁজুন...' : 'Search saved passwords...'}
        className="w-full min-h-[44px] px-4 rounded-2xl app-card border text-sm"
      />
      <div className="space-y-2.5">
        {filtered.length === 0 ? (
          <div className="rounded-2xl app-card border p-6 text-center text-xs app-muted">
            <Lock className="w-6 h-6 mx-auto mb-1.5 opacity-60" />
            {isBangla ? 'এখনো কোনো পাসওয়ার্ড সেভ করা নেই।' : 'No saved credentials yet.'}
          </div>
        ) : (
          filtered.map((item) => {
            const shown = Boolean(revealed[item.id]);
            return (
              <div key={item.id} className="rounded-2xl app-card border p-4 flex items-center justify-between gap-3">
                <div className="min-w-0 flex-1">
                  <div className="text-sm font-bold truncate">{item.site}</div>
                  <div className="text-xs app-muted truncate">
                    {item.category} · {item.username || '—'}
                  </div>
                  <div className="mt-1 text-xs font-mono font-bold truncate">
                    {shown ? item.password : '••••••••••••'}
                  </div>
                </div>
                <div className="flex items-center gap-1 shrink-0">
                  <button
                    type="button"
                    onClick={() => setRevealed((p) => ({ ...p, [item.id]: !shown }))}
                    className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer"
                  >
                    {shown ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      navigator.clipboard?.writeText(item.password);
                      onShowToast(isBangla ? 'পাসওয়ার্ড কপি হয়েছে!' : 'Password copied!');
                    }}
                    className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer"
                  >
                    <Copy className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      const next = entries.filter((x) => x.id !== item.id);
                      setEntries(next);
                      localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
                    }}
                    className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] text-rose-500 flex items-center justify-center cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
};
