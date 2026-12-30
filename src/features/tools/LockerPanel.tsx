import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Download,
  Eye,
  EyeOff,
  File as FileIcon,
  FileText,
  Film,
  FolderPlus,
  Image as ImageIcon,
  KeyRound,
  Lock,
  LockOpen,
  Music,
  Plus,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import {
  BUILT_IN_VAULT_CATEGORIES,
  VaultConfig,
  VaultItemMeta,
  createVaultPassword,
  deleteVaultBlob,
  formatBytes,
  guessVaultCategory,
  loadVaultConfig,
  loadVaultItems,
  readDecryptedVaultFile,
  reencryptVaultPassword,
  saveVaultConfig,
  saveVaultItems,
  storeEncryptedVaultFile,
  verifyVaultPassword,
} from './vaultStorage';

interface LockerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function makeVaultId(): string {
  return `vlt_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function categoryIcon(cat: string) {
  switch (cat) {
    case 'photos':
      return ImageIcon;
    case 'videos':
      return Film;
    case 'audio':
      return Music;
    case 'documents':
      return FileText;
    default:
      return FileIcon;
  }
}

export const LockerPanel: React.FC<LockerPanelProps> = ({ isBangla, onShowToast }) => {
  const [config, setConfig] = useState<VaultConfig | null>(() => loadVaultConfig());
  const [cryptoKey, setCryptoKey] = useState<CryptoKey | null>(null);
  const [items, setItems] = useState<VaultItemMeta[]>(() => loadVaultItems());

  // Unlock / setup form state
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  // Vault workspace state
  const [selectedCategory, setSelectedCategory] = useState<string>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [addCatOpen, setAddCatOpen] = useState(false);
  const [newCatName, setNewCatName] = useState('');
  const [changePwdOpen, setChangePwdOpen] = useState(false);
  const [newPwd, setNewPwd] = useState('');
  const [newPwdConfirm, setNewPwdConfirm] = useState('');
  const [uploadCategory, setUploadCategory] = useState<string>('auto');

  // Preview state
  const [previewItem, setPreviewItem] = useState<VaultItemMeta | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [previewText, setPreviewText] = useState<string | null>(null);

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  const allCategories = useMemo(() => {
    const builtIn = BUILT_IN_VAULT_CATEGORIES.map((c) => ({
      id: c.id,
      label: isBangla ? c.labelBn : c.labelEn,
      isCustom: false,
    }));
    const custom = (config?.customCategories || []).map((name) => ({
      id: `custom:${name}`,
      label: name,
      isCustom: true,
    }));
    return [...builtIn, ...custom];
  }, [config?.customCategories, isBangla]);

  const getCategoryLabel = (id: string) =>
    allCategories.find((c) => c.id === id)?.label ||
    (id.startsWith('custom:') ? id.slice(7) : isBangla ? 'অন্যান্য ফাইল' : 'Other Files');

  const filteredItems = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return items
      .filter((item) => {
        if (selectedCategory !== 'all' && item.category !== selectedCategory) return false;
        if (q && !item.name.toLowerCase().includes(q)) return false;
        return true;
      })
      .sort((a, b) => b.addedAt - a.addedAt);
  }, [items, searchQuery, selectedCategory]);

  const categoryCounts = useMemo(() => {
    const map: Record<string, number> = { all: items.length };
    for (const item of items) {
      map[item.category] = (map[item.category] || 0) + 1;
    }
    return map;
  }, [items]);

  const handleSetup = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthError(null);
    if (password.length < 4) {
      setAuthError(isBangla ? 'কমপক্ষে ৪ অক্ষরের পাসওয়ার্ড দিন।' : 'Password must be at least 4 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setAuthError(isBangla ? 'পাসওয়ার্ড দুটি মেলেনি।' : 'Passwords do not match.');
      return;
    }
    setBusy(true);
    try {
      const { config: created, key } = await createVaultPassword(password);
      setConfig(created);
      setCryptoKey(key);
      setPassword('');
      setConfirmPassword('');
      onShowToast(isBangla ? 'লকার তৈরি হয়েছে।' : 'Locker created.');
    } catch {
      setAuthError(isBangla ? 'লকার তৈরি করতে সমস্যা হয়েছে।' : 'Could not initialize locker.');
    } finally {
      setBusy(false);
    }
  };

  const handleUnlock = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!config) return;
    setAuthError(null);
    setBusy(true);
    try {
      const key = await verifyVaultPassword(password, config);
      if (!key) {
        setAuthError(isBangla ? 'ভুল পাসওয়ার্ড! আবার চেষ্টা করুন।' : 'Wrong password. Please try again.');
        return;
      }
      setCryptoKey(key);
      setPassword('');
    } catch {
      setAuthError(isBangla ? 'আনলক করা যায়নি।' : 'Could not unlock locker.');
    } finally {
      setBusy(false);
    }
  };

  const handleLock = () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    setPreviewUrl(null);
    setPreviewText(null);
    setPreviewItem(null);
    setCryptoKey(null);
    setPassword('');
    setChangePwdOpen(false);
    setAddCatOpen(false);
  };

  const handleImportFiles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const fileList = e.target.files;
    if (!fileList || fileList.length === 0 || !cryptoKey) return;
    setBusy(true);
    const added: VaultItemMeta[] = [];
    try {
      for (let i = 0; i < fileList.length; i++) {
        const file = fileList[i];
        const buffer = await file.arrayBuffer();
        const id = makeVaultId();
        const ivHex = await storeEncryptedVaultFile(id, buffer, cryptoKey);
        const targetCategory =
          uploadCategory !== 'auto'
            ? uploadCategory
            : selectedCategory !== 'all'
              ? selectedCategory
              : guessVaultCategory(file.type || '', file.name);
        added.push({
          id,
          name: file.name,
          mimeType: file.type || 'application/octet-stream',
          size: file.size,
          category: targetCategory,
          addedAt: Date.now() + i,
          ivHex,
        });
      }
      const next = [...added, ...items];
      setItems(next);
      saveVaultItems(next);
      onShowToast(
        isBangla
          ? `${added.length}টি ফাইল এনক্রিপ্ট করে লকারে রাখা হয়েছে`
          : `${added.length} file(s) encrypted & locked`
      );
    } catch {
      onShowToast(isBangla ? 'ফাইল যোগ করতে সমস্যা হয়েছে।' : 'Failed to encrypt file.');
    } finally {
      setBusy(false);
      e.target.value = '';
    }
  };

  const handlePreview = async (item: VaultItemMeta) => {
    if (!cryptoKey) return;
    try {
      const blob = await readDecryptedVaultFile(item, cryptoKey);
      if (!blob) {
        onShowToast(isBangla ? 'ফাইলটি পাওয়া যায়নি।' : 'File data not found.');
        return;
      }
      if (previewUrl) URL.revokeObjectURL(previewUrl);
      const url = URL.createObjectURL(blob);
      setPreviewItem(item);
      setPreviewUrl(url);
      if (
        item.mimeType.startsWith('text/') ||
        /\.(txt|md|csv|json|log|xml)$/i.test(item.name)
      ) {
        const txt = await blob.text();
        setPreviewText(txt.slice(0, 12000));
      } else {
        setPreviewText(null);
      }
    } catch {
      onShowToast(isBangla ? 'ডিক্রিপ্ট করা যায়নি।' : 'Failed to decrypt file.');
    }
  };

  const handleExport = async (item: VaultItemMeta) => {
    if (!cryptoKey) return;
    try {
      const blob = await readDecryptedVaultFile(item, cryptoKey);
      if (!blob) {
        onShowToast(isBangla ? 'ফাইলটি পাওয়া যায়নি।' : 'File data not found.');
        return;
      }
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = item.name;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
      onShowToast(isBangla ? 'ফাইল ডাউনলোড হয়েছে।' : 'File exported.');
    } catch {
      onShowToast(isBangla ? 'এক্সপোর্ট করা যায়নি।' : 'Export failed.');
    }
  };

  const handleDelete = async (item: VaultItemMeta) => {
    const next = items.filter((i) => i.id !== item.id);
    setItems(next);
    saveVaultItems(next);
    await deleteVaultBlob(item.id).catch(() => undefined);
    if (previewItem?.id === item.id) {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
      setPreviewUrl(null);
      setPreviewText(null);
      setPreviewItem(null);
    }
    onShowToast(isBangla ? 'ফাইল মুছে ফেলা হয়েছে।' : 'File deleted from locker.');
  };

  const handleMoveCategory = (itemId: string, nextCategory: string) => {
    const next = items.map((i) => (i.id === itemId ? { ...i, category: nextCategory } : i));
    setItems(next);
    saveVaultItems(next);
    if (previewItem?.id === itemId) {
      setPreviewItem({ ...previewItem, category: nextCategory });
    }
    onShowToast(isBangla ? 'ক্যাটাগরি পরিবর্তন হয়েছে।' : 'Category updated.');
  };

  const handleAddCategory = (e: React.FormEvent) => {
    e.preventDefault();
    if (!config) return;
    const trimmed = newCatName.trim();
    if (!trimmed) return;
    if (config.customCategories.some((c) => c.toLowerCase() === trimmed.toLowerCase())) {
      onShowToast(isBangla ? 'এই ক্যাটাগরি আগেই আছে।' : 'Category already exists.');
      return;
    }
    const nextConfig: VaultConfig = {
      ...config,
      customCategories: [...config.customCategories, trimmed],
    };
    setConfig(nextConfig);
    saveVaultConfig(nextConfig);
    setSelectedCategory(`custom:${trimmed}`);
    setNewCatName('');
    setAddCatOpen(false);
    onShowToast(isBangla ? 'নতুন ক্যাটাগরি যোগ হয়েছে।' : 'Category added.');
  };

  const handleDeleteCustomCategory = (catName: string) => {
    if (!config) return;
    const targetId = `custom:${catName}`;
    const nextConfig: VaultConfig = {
      ...config,
      customCategories: config.customCategories.filter((c) => c !== catName),
    };
    const nextItems = items.map((item) =>
      item.category === targetId ? { ...item, category: 'files' } : item
    );
    setConfig(nextConfig);
    saveVaultConfig(nextConfig);
    setItems(nextItems);
    saveVaultItems(nextItems);
    if (selectedCategory === targetId) setSelectedCategory('all');
    onShowToast(isBangla ? 'ক্যাটাগরি মুছে ফেলা হয়েছে।' : 'Category removed.');
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!config || !cryptoKey) return;
    if (newPwd.length < 4) {
      onShowToast(isBangla ? 'কমপক্ষে ৪ অক্ষরের পাসওয়ার্ড দিন।' : 'Minimum 4 characters required.');
      return;
    }
    if (newPwd !== newPwdConfirm) {
      onShowToast(isBangla ? 'পাসওয়ার্ড দুটি মেলেনি।' : 'Passwords do not match.');
      return;
    }
    setBusy(true);
    try {
      const res = await reencryptVaultPassword(items, cryptoKey, newPwd, config.customCategories);
      setConfig(res.config);
      setCryptoKey(res.key);
      setItems(res.items);
      setNewPwd('');
      setNewPwdConfirm('');
      setChangePwdOpen(false);
      onShowToast(isBangla ? 'পাসওয়ার্ড পরিবর্তন হয়েছে।' : 'Locker password updated.');
    } catch {
      onShowToast(isBangla ? 'পাসওয়ার্ড পরিবর্তন করা যায়নি।' : 'Password update failed.');
    } finally {
      setBusy(false);
    }
  };

  // --- Locked / Setup Screen ---
  if (!cryptoKey) {
    const isSetup = config === null;
    return (
      <div className="max-w-md mx-auto rounded-3xl app-card border p-6 sm:p-8 soft-3d-card">
        <div className="flex flex-col items-center text-center mb-6">
          <div
            className="w-16 h-16 rounded-2xl flex items-center justify-center text-white mb-4 ring-1 ring-inset ring-white/30"
            style={{
              background: 'linear-gradient(145deg, #F59E0B 0%, #B91C1C 100%)',
              boxShadow: '0 14px 28px -8px rgba(185, 28, 28, 0.5)',
            }}
          >
            <Lock className="w-8 h-8" strokeWidth={2.2} />
          </div>
          <h2 className="text-xl font-extrabold tracking-tight">
            {isSetup
              ? isBangla
                ? 'প্রাইভেট লকার তৈরি করুন'
                : 'Set Up Private Locker'
              : isBangla
                ? 'লকার আনলক করুন'
                : 'Unlock Private Locker'}
          </h2>
          <p className="mt-1.5 text-xs app-muted max-w-xs leading-relaxed">
            {isSetup
              ? isBangla
                ? 'ছবি, ভিডিও, অডিও ও যেকোনো ফাইল AES-256 এনক্রিপশনে এই ডিভাইসেই নিরাপদে রাখুন।'
                : 'Keep photos, videos, audio, and any file encrypted locally on this device with AES-256.'
              : isBangla
                ? 'আপনার গোপন ফাইল দেখতে পাসওয়ার্ড দিন।'
                : 'Enter your locker password to view your encrypted files.'}
          </p>
        </div>

        <form onSubmit={isSetup ? handleSetup : handleUnlock} className="space-y-3.5">
          <div>
            <label className="block text-xs font-semibold app-muted mb-1.5">
              {isBangla ? 'পাসওয়ার্ড বা পিন' : 'Password or PIN'}
            </label>
            <div className="relative">
              <input
                type={showPwd ? 'text' : 'password'}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder={isBangla ? 'কমপক্ষে ৪ অক্ষর লিখুন' : 'Enter at least 4 characters'}
                autoComplete={isSetup ? 'new-password' : 'current-password'}
                className="w-full min-h-[48px] pl-4 pr-12 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium focus:outline-none focus:ring-2 focus:ring-[#147D83]/40 dark:focus:ring-[#7FF0E8]/40"
              />
              <button
                type="button"
                onClick={() => setShowPwd((v) => !v)}
                aria-label={showPwd ? 'Hide password' : 'Show password'}
                className="absolute right-1.5 top-1/2 -translate-y-1/2 w-10 h-10 rounded-xl flex items-center justify-center app-muted cursor-pointer"
              >
                {showPwd ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
            </div>
          </div>

          {isSetup && (
            <div>
              <label className="block text-xs font-semibold app-muted mb-1.5">
                {isBangla ? 'পাসওয়ার্ড নিশ্চিত করুন' : 'Confirm password'}
              </label>
              <input
                type={showPwd ? 'text' : 'password'}
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder={isBangla ? 'পুনরায় পাসওয়ার্ড লিখুন' : 'Re-enter your password'}
                autoComplete="new-password"
                className="w-full min-h-[48px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium focus:outline-none focus:ring-2 focus:ring-[#147D83]/40 dark:focus:ring-[#7FF0E8]/40"
              />
            </div>
          )}

          {authError && (
            <p className="text-xs font-semibold text-rose-500 dark:text-rose-400">{authError}</p>
          )}

          <button
            type="submit"
            disabled={busy}
            className="w-full min-h-[48px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press disabled:opacity-60"
          >
            {isSetup ? <Lock className="w-4 h-4" /> : <LockOpen className="w-4 h-4" />}
            <span>
              {busy
                ? isBangla
                  ? 'অপেক্ষা করুন...'
                  : 'Working...'
                : isSetup
                  ? isBangla
                    ? 'লকার সেট করুন'
                    : 'Create Locker'
                  : isBangla
                    ? 'আনলক করুন'
                    : 'Unlock'}
            </span>
          </button>
        </form>

        <p className="mt-5 text-[11px] app-muted text-center leading-relaxed">
          {isBangla
            ? 'নিরাপত্তার জন্য সব ফাইল শুধু আপনার ডিভাইসেই এনক্রিপ্ট হয়ে থাকে—ক্লাউডে আপলোড হয় না।'
            : 'For privacy, all locked files remain encrypted locally on this device and are never uploaded.'}
        </p>
      </div>
    );
  }

  // --- Unlocked Workspace ---
  const totalBytes = items.reduce((s, i) => s + i.size, 0);

  return (
    <div className="space-y-5">
      {/* Action Header Bar */}
      <div className="rounded-3xl app-card border p-4 sm:p-5 soft-3d-card flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="min-w-0">
          <div className="text-sm font-extrabold">
            {isBangla ? 'আপনার গোপন ফাইল লকার' : 'Private Encrypted Vault'}
          </div>
          <div className="mt-0.5 text-xs app-muted tabular-nums">
            <span>
              {items.length} {isBangla ? 'টি ফাইল' : 'files'}
            </span>
            <span className="mx-1.5" aria-hidden="true">·</span>
            <span>{formatBytes(totalBytes)}</span>
            <span className="mx-1.5" aria-hidden="true">·</span>
            <span>{isBangla ? 'AES-256 লোকাল' : 'AES-256 Local'}</span>
          </div>
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          <input
            ref={fileInputRef}
            type="file"
            multiple
            className="hidden"
            onChange={handleImportFiles}
          />
          <button
            type="button"
            disabled={busy}
            onClick={() => fileInputRef.current?.click()}
            className="min-h-[44px] px-4 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer helper-press whitespace-nowrap shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>{isBangla ? 'ফাইল যোগ' : 'Add Files'}</span>
          </button>
          <button
            type="button"
            onClick={() => setChangePwdOpen((v) => !v)}
            aria-label={isBangla ? 'পাসওয়ার্ড পরিবর্তন' : 'Change password'}
            className="min-h-[44px] px-3 rounded-2xl app-surface-bg border border-[var(--app-border)] text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer helper-press whitespace-nowrap shrink-0"
          >
            <KeyRound className="w-4 h-4" />
            <span>{isBangla ? 'পাসওয়ার্ড' : 'Password'}</span>
          </button>
          <button
            type="button"
            onClick={handleLock}
            className="min-h-[44px] px-3 rounded-2xl app-surface-bg border border-[var(--app-border)] text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer helper-press whitespace-nowrap shrink-0"
          >
            <Lock className="w-4 h-4" />
            <span>{isBangla ? 'লক করুন' : 'Lock'}</span>
          </button>
        </div>
      </div>

      {/* Inline Change Password Form */}
      {changePwdOpen && (
        <form
          onSubmit={handleChangePassword}
          className="rounded-2xl app-card border p-4 space-y-3"
        >
          <div className="flex items-center justify-between">
            <div className="text-sm font-bold">
              {isBangla ? 'লকারের পাসওয়ার্ড বদলান' : 'Change Locker Password'}
            </div>
            <button
              type="button"
              onClick={() => setChangePwdOpen(false)}
              className="w-9 h-9 rounded-xl flex items-center justify-center app-muted cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input
              type="password"
              value={newPwd}
              onChange={(e) => setNewPwd(e.target.value)}
              placeholder={isBangla ? 'নতুন পাসওয়ার্ড' : 'New password'}
              className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
            />
            <input
              type="password"
              value={newPwdConfirm}
              onChange={(e) => setNewPwdConfirm(e.target.value)}
              placeholder={isBangla ? 'আবার লিখুন' : 'Confirm new password'}
              className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
            />
          </div>
          <button
            type="submit"
            disabled={busy}
            className="min-h-[42px] px-5 rounded-xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold cursor-pointer helper-press"
          >
            {isBangla ? 'আপডেট করুন' : 'Update Password'}
          </button>
        </form>
      )}

      {/* Search + Upload target category */}
      <div className="flex flex-col sm:flex-row gap-2.5">
        <div className="relative flex-1">
          <Search className="w-4 h-4 app-muted absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={isBangla ? 'লকারে ফাইল খুঁজুন...' : 'Search locked files...'}
            className="w-full min-h-[44px] pl-10 pr-4 rounded-2xl app-card border text-sm focus:outline-none focus:ring-2 focus:ring-[#147D83]/35 dark:focus:ring-[#7FF0E8]/35"
          />
        </div>
        <select
          value={uploadCategory}
          onChange={(e) => setUploadCategory(e.target.value)}
          aria-label={isBangla ? 'যোগ করার ক্যাটাগরি' : 'Target category on upload'}
          className="min-h-[44px] px-3.5 rounded-2xl app-card border text-xs font-semibold shrink-0"
        >
          <option value="auto">{isBangla ? 'ক্যাটাগরি: অটো' : 'Save to: Auto'}</option>
          {allCategories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.label}
            </option>
          ))}
        </select>
      </div>

      {/* Category Filter Tabs */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        <button
          type="button"
          onClick={() => setSelectedCategory('all')}
          className={`min-h-[40px] px-3.5 rounded-xl text-xs font-bold whitespace-nowrap shrink-0 cursor-pointer transition-colors ${
            selectedCategory === 'all'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-card border app-muted hover:text-current'
          }`}
        >
          {isBangla ? 'সব' : 'All'} ({categoryCounts.all || 0})
        </button>
        {allCategories.map((cat) => (
          <div key={cat.id} className="flex items-center shrink-0">
            <button
              type="button"
              onClick={() => setSelectedCategory(cat.id)}
              className={`min-h-[40px] px-3.5 rounded-xl text-xs font-bold whitespace-nowrap cursor-pointer transition-colors ${
                selectedCategory === cat.id
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                  : 'app-card border app-muted hover:text-current'
              }`}
            >
              {cat.label} ({categoryCounts[cat.id] || 0})
            </button>
            {cat.isCustom && (
              <button
                type="button"
                onClick={() => handleDeleteCustomCategory(cat.label)}
                aria-label={`Remove ${cat.label}`}
                className="ml-1 w-7 h-7 rounded-lg app-muted hover:text-rose-500 flex items-center justify-center cursor-pointer"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
        ))}
        <button
          type="button"
          onClick={() => setAddCatOpen((v) => !v)}
          className="min-h-[40px] px-3 rounded-xl app-card border text-xs font-bold inline-flex items-center gap-1 whitespace-nowrap shrink-0 cursor-pointer helper-press"
        >
          <FolderPlus className="w-3.5 h-3.5" />
          <span>{isBangla ? 'ক্যাটাগরি +' : 'New Folder'}</span>
        </button>
      </div>

      {/* Add Custom Category Form */}
      {addCatOpen && (
        <form onSubmit={handleAddCategory} className="flex items-center gap-2">
          <input
            type="text"
            value={newCatName}
            onChange={(e) => setNewCatName(e.target.value)}
            placeholder={isBangla ? 'ক্যাটাগরির নাম লিখুন (যেমন: NID, ব্যাংক)' : 'Category name (e.g., IDs, Personal)'}
            className="flex-1 min-h-[44px] px-3.5 rounded-xl app-card border text-sm"
          />
          <button
            type="submit"
            className="min-h-[44px] px-4 rounded-xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold whitespace-nowrap cursor-pointer helper-press"
          >
            {isBangla ? 'যোগ করুন' : 'Add'}
          </button>
        </form>
      )}

      {/* Files List */}
      {filteredItems.length === 0 ? (
        <div className="rounded-3xl app-card border p-10 text-center">
          <Lock className="w-9 h-9 mx-auto app-muted opacity-70 mb-3" />
          <div className="text-sm font-bold">
            {isBangla ? 'এই ক্যাটাগরিতে কোনো ফাইল নেই' : 'No locked files here yet'}
          </div>
          <p className="mt-1 text-xs app-muted">
            {isBangla
              ? 'ছবি, ভিডিও, অডিও, PDF বা যেকোনো ফাইল যোগ করতে উপরের "ফাইল যোগ" বাটনে চাপুন।'
              : 'Tap "Add Files" above to encrypt photos, videos, audio, PDFs, or any document.'}
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {filteredItems.map((item) => {
            const Icon = categoryIcon(item.category);
            return (
              <div
                key={item.id}
                className="rounded-2xl app-card border p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <button
                  type="button"
                  onClick={() => handlePreview(item)}
                  className="flex items-center gap-3 min-w-0 text-left flex-1 cursor-pointer"
                >
                  <div className="w-11 h-11 rounded-xl app-accent-soft flex items-center justify-center shrink-0">
                    <Icon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-bold truncate">{item.name}</div>
                    <div className="text-[11px] app-muted tabular-nums truncate">
                      <span>{getCategoryLabel(item.category)}</span>
                      <span className="mx-1.5" aria-hidden="true">·</span>
                      <span>{formatBytes(item.size)}</span>
                      <span className="mx-1.5" aria-hidden="true">·</span>
                      <span>{new Date(item.addedAt).toLocaleDateString()}</span>
                    </div>
                  </div>
                </button>

                <div className="flex items-center gap-1.5 shrink-0">
                  <select
                    value={item.category}
                    onChange={(e) => handleMoveCategory(item.id, e.target.value)}
                    aria-label="Move category"
                    className="min-h-[40px] max-w-[125px] px-2 rounded-xl app-surface-bg border border-[var(--app-border)] text-[11px] font-semibold"
                  >
                    {allCategories.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.label}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    onClick={() => handlePreview(item)}
                    aria-label={isBangla ? 'দেখুন' : 'Preview'}
                    className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer helper-press"
                  >
                    <Eye className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => handleExport(item)}
                    aria-label={isBangla ? 'ডাউনলোড' : 'Export'}
                    className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer helper-press"
                  >
                    <Download className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDelete(item)}
                    aria-label={isBangla ? 'মুছে ফেলুন' : 'Delete'}
                    className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] text-rose-500 flex items-center justify-center cursor-pointer helper-press"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Decrypted Preview Modal */}
      {previewItem && previewUrl && (
        <div
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4"
          onClick={() => {
            URL.revokeObjectURL(previewUrl);
            setPreviewUrl(null);
            setPreviewText(null);
            setPreviewItem(null);
          }}
        >
          <div
            className="w-full max-w-2xl max-h-[85vh] rounded-3xl app-card border p-5 flex flex-col gap-4 overflow-hidden"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between gap-3">
              <div className="min-w-0">
                <div className="text-sm font-extrabold truncate">{previewItem.name}</div>
                <div className="text-xs app-muted tabular-nums">
                  {getCategoryLabel(previewItem.category)} · {formatBytes(previewItem.size)}
                </div>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={() => handleExport(previewItem)}
                  className="min-h-[40px] px-3 rounded-xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
                >
                  <Download className="w-4 h-4" />
                  <span>{isBangla ? 'সেভ' : 'Save'}</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    URL.revokeObjectURL(previewUrl);
                    setPreviewUrl(null);
                    setPreviewText(null);
                    setPreviewItem(null);
                  }}
                  className="w-10 h-10 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center cursor-pointer"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>

            <div className="flex-1 overflow-auto rounded-2xl app-surface-bg p-3 flex items-center justify-center min-h-[180px]">
              {previewItem.mimeType.startsWith('image/') ? (
                <img
                  src={previewUrl}
                  alt={previewItem.name}
                  className="max-h-[60vh] max-w-full rounded-xl object-contain"
                />
              ) : previewItem.mimeType.startsWith('video/') ? (
                <video
                  src={previewUrl}
                  controls
                  className="max-h-[60vh] w-full rounded-xl"
                />
              ) : previewItem.mimeType.startsWith('audio/') ? (
                <audio src={previewUrl} controls className="w-full max-w-md" />
              ) : previewText !== null ? (
                <pre className="w-full max-h-[55vh] overflow-auto text-xs whitespace-pre-wrap font-mono leading-relaxed p-2">
                  {previewText}
                </pre>
              ) : previewItem.mimeType === 'application/pdf' ? (
                <iframe
                  src={previewUrl}
                  title={previewItem.name}
                  className="w-full h-[60vh] rounded-xl bg-white"
                />
              ) : (
                <div className="text-center py-8">
                  <FileIcon className="w-10 h-10 mx-auto app-muted mb-2" />
                  <p className="text-xs app-muted">
                    {isBangla
                      ? 'এই ফাইলের প্রিভিউ নেই। উপরের "সেভ" বাটনে ক্লিক করে ডাউনলোড করুন।'
                      : 'No inline preview for this file type. Use Save above to export it.'}
                  </p>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
