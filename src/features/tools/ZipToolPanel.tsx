import React, { useRef, useState } from 'react';
import {
  Archive,
  Download,
  Eye,
  EyeOff,
  File as FileIcon,
  Folder,
  FolderOpen,
  Lock,
  Plus,
  Trash2,
  Upload,
} from 'lucide-react';
import {
  ParsedZip,
  ZipEntryInfo,
  createZipArchive,
  extractZipEntry,
  parseZipBuffer,
} from './zipCrypto';
import { formatBytes } from './vaultStorage';

interface ZipToolPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

function downloadBytes(data: Uint8Array, fileName: string) {
  const safeName = fileName.split('/').pop() || 'file';
  const blob = new Blob([data.slice().buffer as ArrayBuffer], {
    type: 'application/octet-stream',
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = safeName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

export const ZipToolPanel: React.FC<ZipToolPanelProps> = ({ isBangla, onShowToast }) => {
  const [tab, setTab] = useState<'unzip' | 'zip'>('unzip');

  // Unzip state
  const [zipFileName, setZipFileName] = useState<string>('');
  const [parsedZip, setParsedZip] = useState<ParsedZip | null>(null);
  const [unzipPassword, setUnzipPassword] = useState('');
  const [showUnzipPwd, setShowUnzipPwd] = useState(false);
  const [unzipError, setUnzipError] = useState<string | null>(null);
  const [extractedKeys, setExtractedKeys] = useState<Record<number, boolean>>({});
  const [busy, setBusy] = useState(false);

  // Create ZIP state
  const [filesToZip, setFilesToZip] = useState<File[]>([]);
  const [archiveName, setArchiveName] = useState('my-archive');
  const [createPassword, setCreatePassword] = useState('');
  const [showCreatePwd, setShowCreatePwd] = useState(false);

  const zipInputRef = useRef<HTMLInputElement | null>(null);
  const packInputRef = useRef<HTMLInputElement | null>(null);

  const handleOpenZip = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUnzipError(null);
    setExtractedKeys({});
    try {
      const buf = await file.arrayBuffer();
      const parsed = parseZipBuffer(buf);
      setZipFileName(file.name);
      setParsedZip(parsed);
      if (parsed.hasEncryptedEntries) {
        onShowToast(
          isBangla
            ? 'এই ZIP ফাইলে পাসওয়ার্ড আছে—পাসওয়ার্ড দিয়ে আনজিপ করুন।'
            : 'This ZIP is password-protected. Enter the password to extract.'
        );
      }
    } catch {
      setParsedZip(null);
      setZipFileName('');
      setUnzipError(
        isBangla
          ? 'ফাইলটি সঠিক ZIP আর্কাইভ নয় বা নষ্ট হয়ে গেছে।'
          : 'This file is not a valid or readable ZIP archive.'
      );
    } finally {
      e.target.value = '';
    }
  };

  const mapZipError = (err: unknown): string => {
    const code = err instanceof Error ? err.message : '';
    if (code === 'PASSWORD_REQUIRED') {
      return isBangla
        ? 'এই ফাইলটি আনজিপ করতে পাসওয়ার্ড দিন।'
        : 'Please enter the password for this ZIP file.';
    }
    if (code === 'WRONG_PASSWORD') {
      return isBangla
        ? 'ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিয়ে আবার চেষ্টা করুন।'
        : 'Incorrect password. Please try again.';
    }
    if (code === 'UNSUPPORTED_DEFLATE') {
      return isBangla
        ? 'আপনার ব্রাউজারে DecompressionStream সাপোর্ট নেই।'
        : 'Your browser does not support in-browser DEFLATE extraction.';
    }
    return isBangla
      ? 'ফাইলটি আনজিপ করা যায়নি।'
      : 'Could not extract this entry.';
  };

  const handleExtractSingle = async (entry: ZipEntryInfo) => {
    if (!parsedZip || entry.isDirectory) return;
    setUnzipError(null);
    setBusy(true);
    try {
      const data = await extractZipEntry(parsedZip, entry, unzipPassword);
      downloadBytes(data, entry.name);
      setExtractedKeys((prev) => ({ ...prev, [entry.index]: true }));
      onShowToast(
        isBangla
          ? `"${entry.name.split('/').pop()}" আনজিপ হয়েছে!`
          : `Extracted "${entry.name.split('/').pop()}"`
      );
    } catch (err) {
      setUnzipError(mapZipError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleExtractAll = async () => {
    if (!parsedZip) return;
    const files = parsedZip.entries.filter((e) => !e.isDirectory);
    if (files.length === 0) return;
    setUnzipError(null);
    setBusy(true);
    let okCount = 0;
    try {
      for (const entry of files) {
        const data = await extractZipEntry(parsedZip, entry, unzipPassword);
        downloadBytes(data, entry.name);
        setExtractedKeys((prev) => ({ ...prev, [entry.index]: true }));
        okCount++;
        // Small gap so browsers don't coalesce multiple downloads
        if (files.length > 1) {
          await new Promise((r) => setTimeout(r, 180));
        }
      }
      onShowToast(
        isBangla
          ? `সবগুলো (${okCount}টি) ফাইল আনজিপ হয়ে গেছে!`
          : `Extracted all ${okCount} file(s)!`
      );
    } catch (err) {
      setUnzipError(mapZipError(err));
    } finally {
      setBusy(false);
    }
  };

  const handlePickFilesToZip = (e: React.ChangeEvent<HTMLInputElement>) => {
    const picked = e.target.files;
    if (!picked || picked.length === 0) return;
    setFilesToZip((prev) => [...prev, ...Array.from(picked)]);
    e.target.value = '';
  };

  const handleCreateZip = async () => {
    if (filesToZip.length === 0) return;
    setBusy(true);
    try {
      const payload = await Promise.all(
        filesToZip.map(async (f) => ({
          name: f.name,
          data: new Uint8Array(await f.arrayBuffer()),
        }))
      );
      const blob = await createZipArchive(payload, createPassword.trim() || undefined);
      const cleanName = (archiveName.trim() || 'my-archive').replace(/\.zip$/i, '');
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${cleanName}.zip`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
      onShowToast(
        createPassword.trim()
          ? isBangla
            ? 'পাসওয়ার্ডযুক্ত ZIP তৈরি ও ডাউনলোড হয়েছে!'
            : 'Password-protected ZIP created!'
          : isBangla
            ? 'ZIP তৈরি ও ডাউনলোড হয়েছে!'
            : 'ZIP archive created!'
      );
    } catch {
      onShowToast(isBangla ? 'ZIP তৈরি করা যায়নি।' : 'Failed to create ZIP archive.');
    } finally {
      setBusy(false);
    }
  };

  const fileEntries = parsedZip ? parsedZip.entries.filter((e) => !e.isDirectory) : [];

  return (
    <div className="space-y-5">
      {/* Mode Switcher */}
      <div className="grid grid-cols-2 gap-1.5 p-1.5 rounded-2xl app-card border">
        <button
          type="button"
          onClick={() => setTab('unzip')}
          className={`min-h-[44px] rounded-xl text-xs font-bold flex items-center justify-center gap-2 cursor-pointer transition-colors ${
            tab === 'unzip'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted hover:text-current'
          }`}
        >
          <FolderOpen className="w-4 h-4" />
          <span>{isBangla ? 'আনজিপ (Unzip)' : 'Unzip'}</span>
        </button>
        <button
          type="button"
          onClick={() => setTab('zip')}
          className={`min-h-[44px] rounded-xl text-xs font-bold flex items-center justify-center gap-2 cursor-pointer transition-colors ${
            tab === 'zip'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted hover:text-current'
          }`}
        >
          <Archive className="w-4 h-4" />
          <span>{isBangla ? 'জিপ তৈরি (Create ZIP)' : 'Create ZIP'}</span>
        </button>
      </div>

      {tab === 'unzip' ? (
        <div className="space-y-4">
          <input
            ref={zipInputRef}
            type="file"
            accept=".zip,application/zip,application/x-zip-compressed"
            className="hidden"
            onChange={handleOpenZip}
          />
          <button
            type="button"
            onClick={() => zipInputRef.current?.click()}
            className="w-full rounded-3xl app-card border border-dashed p-8 flex flex-col items-center justify-center gap-2 text-center cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
          >
            <div className="w-12 h-12 rounded-2xl app-accent-soft flex items-center justify-center">
              <Upload className="w-6 h-6" />
            </div>
            <div className="text-sm font-extrabold">
              {zipFileName || (isBangla ? 'ZIP ফাইল বাছাই করুন' : 'Choose a ZIP file')}
            </div>
            <div className="text-xs app-muted">
              {isBangla
                ? 'সাধারণ ও পাসওয়ার্ডযুক্ত (ZipCrypto এবং AES-128/256) উভয়ই সাপোর্ট করে'
                : 'Supports standard & password-protected ZIPs (ZipCrypto & AES-128/256)'}
            </div>
          </button>

          {parsedZip && (
            <div className="rounded-3xl app-card border p-4 sm:p-5 space-y-4">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="text-sm font-extrabold truncate">{zipFileName}</div>
                  <div className="text-xs app-muted tabular-nums">
                    {fileEntries.length} {isBangla ? 'টি ফাইল' : 'file(s)'}
                    {parsedZip.hasEncryptedEntries && (
                      <>
                        <span className="mx-1.5" aria-hidden="true">·</span>
                        <span className="text-amber-600 dark:text-amber-400 font-semibold">
                          {isBangla ? 'পাসওয়ার্ড সুরক্ষিত' : 'Password protected'}
                        </span>
                      </>
                    )}
                  </div>
                </div>
                <button
                  type="button"
                  disabled={busy || fileEntries.length === 0}
                  onClick={handleExtractAll}
                  className="min-h-[44px] px-4 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold inline-flex items-center justify-center gap-1.5 cursor-pointer helper-press whitespace-nowrap shrink-0 disabled:opacity-60"
                >
                  <Download className="w-4 h-4" />
                  <span>{isBangla ? 'সবগুলো আনজিপ' : 'Extract All'}</span>
                </button>
              </div>

              {parsedZip.hasEncryptedEntries && (
                <div>
                  <label className="block text-xs font-semibold app-muted mb-1.5">
                    {isBangla ? 'ZIP পাসওয়ার্ড' : 'ZIP Password'}
                  </label>
                  <div className="relative">
                    <Lock className="w-4 h-4 app-muted absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                    <input
                      type={showUnzipPwd ? 'text' : 'password'}
                      value={unzipPassword}
                      onChange={(e) => {
                        setUnzipPassword(e.target.value);
                        if (unzipError) setUnzipError(null);
                      }}
                      placeholder={
                        isBangla ? 'ফাইলের পাসওয়ার্ড এখানে লিখুন' : 'Enter archive password'
                      }
                      className="w-full min-h-[46px] pl-10 pr-12 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-medium focus:outline-none focus:ring-2 focus:ring-[#147D83]/40 dark:focus:ring-[#7FF0E8]/40"
                    />
                    <button
                      type="button"
                      onClick={() => setShowUnzipPwd((v) => !v)}
                      className="absolute right-1.5 top-1/2 -translate-y-1/2 w-9 h-9 rounded-xl flex items-center justify-center app-muted cursor-pointer"
                    >
                      {showUnzipPwd ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                    </button>
                  </div>
                </div>
              )}

              {unzipError && (
                <p className="text-xs font-semibold text-rose-500 dark:text-rose-400">
                  {unzipError}
                </p>
              )}

              <div className="divide-y divide-[var(--app-border)]">
                {parsedZip.entries.map((entry) => (
                  <div
                    key={entry.index}
                    className="py-3 flex items-center justify-between gap-3"
                  >
                    <div className="flex items-center gap-3 min-w-0 flex-1">
                      <div className="w-9 h-9 rounded-xl app-surface-bg border border-[var(--app-border)] flex items-center justify-center shrink-0">
                        {entry.isDirectory ? (
                          <Folder className="w-4 h-4 app-muted" />
                        ) : entry.encrypted ? (
                          <Lock className="w-4 h-4 text-amber-500" />
                        ) : (
                          <FileIcon className="w-4 h-4 app-accent-text" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <div className="text-xs font-bold truncate">{entry.name}</div>
                        <div className="text-[11px] app-muted tabular-nums">
                          {entry.isDirectory
                            ? isBangla
                              ? 'ফোল্ডার'
                              : 'Folder'
                            : formatBytes(entry.uncompressedSize)}
                          {entry.encrypted && (
                            <>
                              <span className="mx-1.5" aria-hidden="true">·</span>
                              <span>
                                {entry.encryptionType === 'aes'
                                  ? `AES-${entry.aesStrength === 1 ? '128' : entry.aesStrength === 2 ? '192' : '256'}`
                                  : 'ZipCrypto'}
                              </span>
                            </>
                          )}
                          {extractedKeys[entry.index] && (
                            <>
                              <span className="mx-1.5" aria-hidden="true">·</span>
                              <span className="text-emerald-600 dark:text-emerald-400 font-semibold">
                                {isBangla ? 'আনজিপ সম্পন্ন' : 'Extracted'}
                              </span>
                            </>
                          )}
                        </div>
                      </div>
                    </div>

                    {!entry.isDirectory && (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleExtractSingle(entry)}
                        className="min-h-[38px] px-3 rounded-xl app-surface-bg border border-[var(--app-border)] text-xs font-bold inline-flex items-center gap-1 cursor-pointer helper-press shrink-0 whitespace-nowrap disabled:opacity-50"
                      >
                        <Download className="w-3.5 h-3.5" />
                        <span>{isBangla ? 'আনজিপ' : 'Extract'}</span>
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      ) : (
        <div className="rounded-3xl app-card border p-5 space-y-4">
          <input
            ref={packInputRef}
            type="file"
            multiple
            className="hidden"
            onChange={handlePickFilesToZip}
          />
          <button
            type="button"
            onClick={() => packInputRef.current?.click()}
            className="w-full min-h-[52px] rounded-2xl app-surface-bg border border-dashed border-[var(--app-border)] flex items-center justify-center gap-2 text-xs font-bold cursor-pointer helper-press"
          >
            <Plus className="w-4 h-4" />
            <span>{isBangla ? 'জিপ করতে ফাইল যোগ করুন' : 'Add files to compress'}</span>
          </button>

          {filesToZip.length > 0 && (
            <div className="divide-y divide-[var(--app-border)]">
              {filesToZip.map((f, idx) => (
                <div
                  key={`${f.name}-${idx}`}
                  className="py-2.5 flex items-center justify-between gap-2"
                >
                  <div className="min-w-0">
                    <div className="text-xs font-bold truncate">{f.name}</div>
                    <div className="text-[11px] app-muted tabular-nums">{formatBytes(f.size)}</div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setFilesToZip((prev) => prev.filter((_, i) => i !== idx))}
                    className="w-9 h-9 rounded-xl text-rose-500 flex items-center justify-center cursor-pointer"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))}
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold app-muted mb-1.5">
                {isBangla ? 'ZIP ফাইলের নাম' : 'Archive name'}
              </label>
              <input
                type="text"
                value={archiveName}
                onChange={(e) => setArchiveName(e.target.value)}
                className="w-full min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold app-muted mb-1.5">
                {isBangla ? 'পাসওয়ার্ড (ঐচ্ছিক)' : 'Password (optional)'}
              </label>
              <div className="relative">
                <input
                  type={showCreatePwd ? 'text' : 'password'}
                  value={createPassword}
                  onChange={(e) => setCreatePassword(e.target.value)}
                  placeholder={isBangla ? 'ফাঁকা রাখলে পাসওয়ার্ড ছাড়া' : 'Leave empty for no password'}
                  className="w-full min-h-[44px] pl-3.5 pr-11 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
                />
                <button
                  type="button"
                  onClick={() => setShowCreatePwd((v) => !v)}
                  className="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-9 rounded-lg flex items-center justify-center app-muted cursor-pointer"
                >
                  {showCreatePwd ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>
          </div>

          <button
            type="button"
            disabled={busy || filesToZip.length === 0}
            onClick={handleCreateZip}
            className="w-full min-h-[48px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press disabled:opacity-50"
          >
            <Archive className="w-4 h-4" />
            <span>
              {busy
                ? isBangla
                  ? 'তৈরি হচ্ছে...'
                  : 'Creating...'
                : isBangla
                  ? 'ZIP তৈরি ও ডাউনলোড'
                  : 'Create & Download ZIP'}
            </span>
          </button>
        </div>
      )}
    </div>
  );
};
