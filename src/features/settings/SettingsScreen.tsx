import React, { useState } from 'react';
import {
  ArrowLeft,
  Bell,
  ChevronRight,
  Download,
  Folder,
  Globe,
  Info,
  Layers,
  LogOut,
  Menu,
  Moon,
  RefreshCw,
  SlidersHorizontal,
  Smartphone,
  Trash2,
  Wifi,
  X,
} from 'lucide-react';
import { User } from 'firebase/auth';
import {
  AppSettings,
  LanguageCode,
  QUALITY_OPTIONS,
  ROBOT_ICON_PATH,
  ThemeMode,
} from '../../types/app';
import { getQualityLabel, StringResources } from '../../i18n/strings';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { isOnCellularNetwork } from '../../utils/format';
import { loadGithubRepo, saveGithubRepo } from '../../utils/storage';

function parseGithubRepo(input: string): string | null {
  const cleaned = input.trim().replace(/^https?:\/\/(www\.)?github\.com\//i, '').replace(/\.git$/i, '').replace(/^\/+|\/+$/g, '');
  const parts = cleaned.split('/');
  if (parts.length < 2) return null;
  const owner = parts[0];
  const repo = parts[1];
  if (!/^[A-Za-z0-9_.-]+$/.test(owner) || !/^[A-Za-z0-9_.-]+$/.test(repo)) return null;
  return `${owner}/${repo}`;
}

interface SettingsScreenProps {
  strings: StringResources;
  settings: AppSettings;
  user: User | null;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
  onRequestNotifications: (enabled: boolean) => Promise<void>;
  onClearLocalCache: () => Promise<void>;
  onSwitchAccount: () => void;
  onSignOut: () => void;
  onDownloadAndroidZip: () => Promise<void>;
  onOpenMenu: () => void;
  onBack?: () => void;
  notificationPermission: NotificationPermission | 'unsupported';
}

export const SettingsScreen: React.FC<SettingsScreenProps> = ({
  strings,
  settings,
  user,
  onUpdateSettings,
  onRequestNotifications,
  onClearLocalCache,
  onSwitchAccount,
  onSignOut,
  onDownloadAndroidZip,
  onOpenMenu,
  onBack,
  notificationPermission,
}) => {
  const [clearDialogOpen, setClearDialogOpen] = useState(false);
  const [folderDialogOpen, setFolderDialogOpen] = useState(false);
  const [folderDraft, setFolderDraft] = useState(settings.downloadFolder);
  const [zipLoading, setZipLoading] = useState(false);
  const [zipError, setZipError] = useState<string | null>(null);
  const [repoInput, setRepoInput] = useState(() => loadGithubRepo());
  const [savedRepo, setSavedRepo] = useState(() => loadGithubRepo());
  const [updateChecking, setUpdateChecking] = useState(false);
  const [updateStatus, setUpdateStatus] = useState<string | null>(null);
  const [latestApkUrl, setLatestApkUrl] = useState<string | null>(() => {
    const initial = loadGithubRepo();
    return initial ? `https://github.com/${initial}/releases/latest/download/MyHelper-latest.apk` : null;
  });

  const networkInfo = isOnCellularNetwork();

  const handleCheckGithubUpdate = async () => {
    const parsed = parseGithubRepo(repoInput);
    if (!parsed) {
      setUpdateStatus(strings.githubInvalidRepo);
      return;
    }
    saveGithubRepo(parsed);
    setSavedRepo(parsed);
    setRepoInput(parsed);
    setUpdateChecking(true);
    setUpdateStatus(null);
    try {
      const res = await fetch(`https://api.github.com/repos/${parsed}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (res.status === 404) {
        setUpdateStatus(strings.githubNoReleaseYet);
        setLatestApkUrl(`https://github.com/${parsed}/releases`);
        return;
      }
      if (!res.ok) throw new Error('GitHub error');
      const data = await res.json();
      const tag = typeof data?.tag_name === 'string' ? data.tag_name : '';
      let apkUrl = `https://github.com/${parsed}/releases/latest/download/MyHelper-latest.apk`;
      if (Array.isArray(data?.assets)) {
        const latestAsset = data.assets.find((a: { name?: string; browser_download_url?: string }) => a?.name === 'MyHelper-latest.apk');
        const anyApk = data.assets.find((a: { name?: string; browser_download_url?: string }) => typeof a?.name === 'string' && a.name.endsWith('.apk'));
        const chosen = latestAsset || anyApk;
        if (chosen && typeof chosen.browser_download_url === 'string' && chosen.browser_download_url.startsWith('https://')) {
          apkUrl = chosen.browser_download_url;
        }
      }
      setLatestApkUrl(apkUrl);
      const cleanTag = tag.replace(/^v/i, '');
      setUpdateStatus(
        cleanTag && cleanTag !== strings.versionValue
          ? `${strings.githubUpdateFound}: ${tag}`
          : `${strings.githubUpToDate}${tag ? ` (${tag})` : ''}`
      );
    } catch {
      setUpdateStatus(strings.githubCheckFailed);
    } finally {
      setUpdateChecking(false);
    }
  };

  const handleZip = async () => {
    setZipLoading(true);
    setZipError(null);
    try {
      await onDownloadAndroidZip();
    } catch {
      setZipError(strings.androidZipError);
    } finally {
      setZipLoading(false);
    }
  };

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-16 animate-page-enter">
      <header className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          {onBack && (
            <button
              type="button"
              onClick={onBack}
              aria-label={strings.navHome}
              className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
          )}
          <h1 className="text-2xl sm:text-[28px] font-extrabold tracking-tight truncate">
            {strings.settingsTitle}
          </h1>
        </div>
        <button
          type="button"
          onClick={onOpenMenu}
          aria-label={strings.menuTitle}
          className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>

      <div className="mt-6 space-y-7">
        {/* Account */}
        {user && (
          <section>
            <h2 className="text-xs font-bold app-muted px-2 mb-2.5">
              {strings.menuAccount}
            </h2>
            <div className="rounded-3xl app-card border p-4 sm:p-5 soft-3d-card flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex items-center gap-3.5 min-w-0">
                {user.photoURL ? (
                  <img
                    src={user.photoURL}
                    alt={user.displayName || user.email || 'Account'}
                    referrerPolicy="no-referrer"
                    className="w-12 h-12 rounded-full object-cover shrink-0 border border-[var(--app-border)]"
                  />
                ) : (
                  <div className="w-12 h-12 rounded-full app-accent-soft flex items-center justify-center font-bold shrink-0">
                    {(user.displayName || user.email || 'U').charAt(0).toUpperCase()}
                  </div>
                )}
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-bold truncate">
                    {user.displayName || strings.menuAccount}
                  </div>
                  <div className="text-xs app-muted truncate">{user.email}</div>
                  <div className="text-[11px] app-accent-text font-medium mt-0.5">
                    {strings.menuCloudSynced}
                  </div>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={onSwitchAccount}
                  className="min-h-[42px] px-3.5 rounded-2xl app-accent-soft text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press whitespace-nowrap"
                >
                  <RefreshCw className="w-3.5 h-3.5" />
                  <span>{strings.menuSwitchAccount}</span>
                </button>
                <button
                  type="button"
                  onClick={onSignOut}
                  className="min-h-[42px] px-3.5 rounded-2xl text-rose-500 hover:bg-rose-500/10 text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press whitespace-nowrap"
                >
                  <LogOut className="w-4 h-4" />
                  <span>{strings.menuSignOut}</span>
                </button>
              </div>
            </div>
          </section>
        )}

        {/* General */}
        <section>
          <h2 className="text-xs font-bold app-muted px-2 mb-2.5">
            {strings.sectionGeneral}
          </h2>
          <div className="rounded-3xl app-card border divide-y divide-[var(--app-border)] soft-3d-card overflow-hidden">
            <div className="p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-center gap-3.5">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Globe className="w-5 h-5" />
                </div>
                <span className="text-sm sm:text-[15px] font-bold">{strings.languageLabel}</span>
              </div>
              <div className="flex items-center gap-1 p-1 rounded-2xl app-surface-bg border border-[var(--app-border)] shrink-0">
                {(
                  [
                    { id: 'en', label: strings.languageEnglish },
                    { id: 'bn', label: strings.languageBengali },
                  ] as Array<{ id: LanguageCode; label: string }>
                ).map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => onUpdateSettings({ language: opt.id })}
                    className={`min-h-[38px] px-4 rounded-xl text-xs font-semibold cursor-pointer helper-press whitespace-nowrap ${
                      settings.language === opt.id
                        ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                        : 'app-muted'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-center gap-3.5">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Moon className="w-5 h-5" />
                </div>
                <span className="text-sm sm:text-[15px] font-bold">{strings.themeLabel}</span>
              </div>
              <div className="flex items-center gap-1 p-1 rounded-2xl app-surface-bg border border-[var(--app-border)] shrink-0">
                {(
                  [
                    { id: 'system', label: strings.themeSystem },
                    { id: 'light', label: strings.themeLight },
                    { id: 'dark', label: strings.themeDark },
                  ] as Array<{ id: ThemeMode; label: string }>
                ).map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => onUpdateSettings({ themeMode: opt.id })}
                    className={`min-h-[38px] px-3.5 rounded-xl text-xs font-semibold cursor-pointer helper-press whitespace-nowrap ${
                      settings.themeMode === opt.id
                        ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                        : 'app-muted'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>

            {/* Default Quality */}
            <div className="p-4 sm:p-5 flex flex-col gap-3">
              <div className="flex items-center gap-3.5">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <SlidersHorizontal className="w-5 h-5" />
                </div>
                <div>
                  <div className="text-sm sm:text-[15px] font-bold">{strings.defaultQualityLabel}</div>
                  <div className="text-xs app-muted">{strings.defaultQualityHint}</div>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-1.5 p-1 rounded-2xl app-surface-bg border border-[var(--app-border)]">
                {QUALITY_OPTIONS.map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => onUpdateSettings({ defaultQuality: opt.id })}
                    className={`min-h-[36px] px-3 rounded-xl text-xs font-semibold whitespace-nowrap shrink-0 cursor-pointer helper-press ${
                      settings.defaultQuality === opt.id
                        ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                        : 'app-muted'
                    }`}
                  >
                    {getQualityLabel(strings, opt.id)}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* Downloads */}
        <section>
          <h2 className="text-xs font-bold app-muted px-2 mb-2.5">
            {strings.sectionDownloads}
          </h2>
          <div className="rounded-3xl app-card border divide-y divide-[var(--app-border)] soft-3d-card overflow-hidden">
            <button
              type="button"
              onClick={() => {
                setFolderDraft(settings.downloadFolder);
                setFolderDialogOpen(true);
              }}
              className="w-full p-4 sm:p-5 flex items-center justify-between gap-3 text-left hover:bg-black/3 dark:hover:bg-white/4 cursor-pointer"
            >
              <div className="flex items-center gap-3.5 min-w-0">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Folder className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-bold">{strings.downloadFolderLabel}</div>
                  <div className="text-xs font-mono app-accent-text truncate">{settings.downloadFolder}</div>
                  <div className="mt-0.5 text-[11px] app-muted">{strings.downloadFolderBrowserNote}</div>
                </div>
              </div>
              <ChevronRight className="w-5 h-5 app-muted shrink-0" />
            </button>

            <div className="p-4 sm:p-5 flex items-center justify-between gap-3">
              <div className="flex items-center gap-3.5 min-w-0">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Wifi className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-bold">{strings.wifiOnlyLabel}</div>
                  <div className="text-xs app-muted">{strings.wifiOnlyHint}</div>
                  {!networkInfo.supported && settings.wifiOnly && (
                    <div className="mt-0.5 text-[11px] text-amber-500">{strings.wifiOnlyUnavailableNote}</div>
                  )}
                </div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={settings.wifiOnly}
                onClick={() => onUpdateSettings({ wifiOnly: !settings.wifiOnly })}
                className={`relative w-12 h-7 rounded-full transition-colors cursor-pointer shrink-0 ${
                  settings.wifiOnly ? 'bg-[#147D83] dark:bg-[#7FF0E8]' : 'bg-slate-400/50 dark:bg-white/20'
                }`}
              >
                <span
                  className={`absolute top-1 left-1 w-5 h-5 rounded-full transition-transform ${
                    settings.wifiOnly ? 'translate-x-5 bg-white dark:bg-black' : 'translate-x-0 bg-white'
                  }`}
                />
              </button>
            </div>

            <div className="p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-center gap-3.5">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Layers className="w-5 h-5" />
                </div>
                <div>
                  <div className="text-sm sm:text-[15px] font-bold">{strings.simultaneousLabel}</div>
                  <div className="text-xs app-muted">{strings.simultaneousHint}</div>
                </div>
              </div>
              <div className="flex items-center gap-1 p-1 rounded-2xl app-surface-bg border border-[var(--app-border)] shrink-0">
                {([1, 2, 3] as const).map((count) => (
                  <button
                    key={count}
                    type="button"
                    onClick={() => onUpdateSettings({ maxSimultaneous: count })}
                    className={`min-w-[44px] min-h-[38px] rounded-xl text-xs font-mono tabular-nums font-bold cursor-pointer helper-press ${
                      settings.maxSimultaneous === count
                        ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                        : 'app-muted'
                    }`}
                  >
                    {count}
                  </button>
                ))}
              </div>
            </div>

            <div className="p-4 sm:p-5 flex items-center justify-between gap-3">
              <div className="flex items-center gap-3.5 min-w-0">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <Bell className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-bold">{strings.notificationsLabel}</div>
                  <div className="text-xs app-muted">{strings.notificationsHint}</div>
                  {notificationPermission === 'denied' && (
                    <div className="mt-0.5 text-[11px] text-rose-500">{strings.notificationsBlockedNote}</div>
                  )}
                </div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={settings.notificationsEnabled}
                onClick={() => onRequestNotifications(!settings.notificationsEnabled)}
                className={`relative w-12 h-7 rounded-full transition-colors cursor-pointer shrink-0 ${
                  settings.notificationsEnabled ? 'bg-[#147D83] dark:bg-[#7FF0E8]' : 'bg-slate-400/50 dark:bg-white/20'
                }`}
              >
                <span
                  className={`absolute top-1 left-1 w-5 h-5 rounded-full transition-transform ${
                    settings.notificationsEnabled ? 'translate-x-5 bg-white dark:bg-black' : 'translate-x-0 bg-white'
                  }`}
                />
              </button>
            </div>
          </div>
        </section>

        {/* Storage */}
        <section>
          <h2 className="text-xs font-bold app-muted px-2 mb-2.5">{strings.sectionData}</h2>
          <div className="rounded-3xl app-card border soft-3d-card overflow-hidden">
            <button
              type="button"
              onClick={() => setClearDialogOpen(true)}
              className="w-full p-4 sm:p-5 flex items-center justify-between gap-3 text-left hover:bg-rose-500/8 cursor-pointer helper-press"
            >
              <div className="flex items-center gap-3.5 min-w-0">
                <div className="w-10 h-10 rounded-2xl bg-rose-500/12 text-rose-500 flex items-center justify-center shrink-0">
                  <Trash2 className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-bold text-rose-500">
                    {strings.clearWebDataLabel}
                  </div>
                  <div className="text-xs app-muted">{strings.clearWebDataHint}</div>
                </div>
              </div>
              <ChevronRight className="w-5 h-5 text-rose-500/70 shrink-0" />
            </button>
          </div>
        </section>

        {/* About */}
        <section>
          <h2 className="text-xs font-bold app-muted px-2 mb-2.5">{strings.sectionAbout}</h2>
          <div className="rounded-3xl app-card border p-5 soft-3d-card">
            <div className="flex items-center gap-4">
              <div className="w-14 h-14 rounded-2xl overflow-hidden shrink-0 ring-1 ring-white/15">
                <img src={ROBOT_ICON_PATH} alt={strings.appName} className="w-full h-full object-cover" />
              </div>
              <div className="min-w-0">
                <h3 className="text-lg font-extrabold">{strings.appName}</h3>
                <p className="text-xs app-muted flex flex-wrap items-center gap-1.5">
                  <span className="font-mono tabular-nums">
                    {strings.versionLabel} {strings.versionValue}
                  </span>
                  <span aria-hidden="true">·</span>
                  <span>{strings.phaseValue}</span>
                </p>
              </div>
            </div>

            <p className="mt-3 text-xs leading-relaxed app-muted flex items-start gap-2">
              <Info className="w-4 h-4 shrink-0 mt-0.5 app-accent-text" />
              <span>{strings.localOnlyNote}</span>
            </p>

            <div className="mt-5 pt-4 border-t border-[var(--app-border)] space-y-3">
              <div className="flex items-start gap-2.5">
                <div className="w-9 h-9 rounded-xl app-accent-soft flex items-center justify-center shrink-0">
                  <Smartphone className="w-4 h-4" />
                </div>
                <div>
                  <h4 className="text-sm font-bold">{strings.githubUpdatesTitle}</h4>
                  <p className="mt-0.5 text-xs leading-relaxed app-muted">{strings.githubUpdatesHint}</p>
                </div>
              </div>

              <div className="flex flex-col sm:flex-row gap-2">
                <input
                  type="text"
                  value={repoInput}
                  onChange={(e) => setRepoInput(e.target.value)}
                  placeholder={strings.githubRepoPlaceholder}
                  aria-label={strings.githubRepoLabel}
                  className="flex-1 min-h-[44px] px-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-xs sm:text-sm font-mono"
                />
                <button
                  type="button"
                  onClick={handleCheckGithubUpdate}
                  disabled={updateChecking}
                  className="min-h-[44px] px-4 rounded-2xl app-accent-soft text-xs font-bold whitespace-nowrap cursor-pointer helper-press disabled:opacity-60"
                >
                  {updateChecking ? strings.githubChecking : strings.githubCheckUpdate}
                </button>
              </div>

              {updateStatus && (
                <p className="text-xs font-semibold app-accent-text">{updateStatus}</p>
              )}

              <div className="flex flex-wrap items-center gap-2 pt-1">
                {latestApkUrl && (
                  <a
                    href={latestApkUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="min-h-[46px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold inline-flex items-center gap-2 shadow-lg helper-press"
                  >
                    <Download className="w-4 h-4" />
                    <span>{strings.githubDownloadApk}</span>
                  </a>
                )}
                {savedRepo && !latestApkUrl && (
                  <a
                    href={`https://github.com/${savedRepo}/releases/latest/download/MyHelper-latest.apk`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="min-h-[46px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold inline-flex items-center gap-2 shadow-lg helper-press"
                  >
                    <Download className="w-4 h-4" />
                    <span>{strings.githubDownloadApk}</span>
                  </a>
                )}
                <button
                  type="button"
                  onClick={handleZip}
                  disabled={zipLoading}
                  className="min-h-[42px] px-4 rounded-2xl border border-[var(--app-border)] text-xs font-semibold inline-flex items-center gap-1.5 app-muted hover:text-[var(--app-text)] cursor-pointer helper-press disabled:opacity-60"
                >
                  <Download className="w-3.5 h-3.5" />
                  <span>{zipLoading ? strings.androidZipPreparing : strings.downloadAndroidZip}</span>
                </button>
              </div>
              {zipError && <p className="text-xs text-rose-500">{zipError}</p>}
            </div>
          </div>
        </section>
      </div>

      {folderDialogOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setFolderDialogOpen(false)}
        >
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const clean = folderDraft.trim().replace(/^\/+|\/+$/g, '');
              onUpdateSettings({ downloadFolder: clean || 'Downloads/MyHelper' });
              setFolderDialogOpen(false);
            }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-sm rounded-3xl app-card border p-6 soft-3d-card animate-page-enter"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold">{strings.folderDialogTitle}</h2>
              <button
                type="button"
                onClick={() => setFolderDialogOpen(false)}
                aria-label={strings.close}
                className="w-9 h-9 rounded-2xl flex items-center justify-center app-muted cursor-pointer helper-press"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <label className="block mt-4 text-xs font-semibold app-muted">{strings.folderInputLabel}</label>
            <input
              type="text"
              value={folderDraft}
              onChange={(e) => setFolderDraft(e.target.value)}
              className="mt-1.5 w-full min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm font-mono"
            />
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setFolderDialogOpen(false)}
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold app-muted cursor-pointer helper-press"
              >
                {strings.cancel}
              </button>
              <button
                type="submit"
                className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold cursor-pointer helper-press"
              >
                {strings.folderSaveBtn}
              </button>
            </div>
          </form>
        </div>
      )}

      <ConfirmDialog
        open={clearDialogOpen}
        title={strings.clearWebDataConfirmTitle}
        body={strings.clearWebDataConfirmBody}
        confirmLabel={strings.clearWebDataAction}
        cancelLabel={strings.cancel}
        destructive
        onCancel={() => setClearDialogOpen(false)}
        onConfirm={async () => {
          setClearDialogOpen(false);
          await onClearLocalCache();
        }}
      />
    </div>
  );
};
