import React, { useEffect, useRef, useState } from 'react';
import {
  Globe,
  Menu,
  MoreVertical,
  Pencil,
  Plus,
  Smartphone,
  Trash2,
  X,
} from 'lucide-react';
import { WebAppItem } from '../../types/app';
import { StringResources } from '../../i18n/strings';
import { getFaviconUrl, getHostLabel, normalizeWebAppUrl } from '../../utils/format';
import { ConfirmDialog } from '../../components/ConfirmDialog';

const ICON_COLORS = [
  '#1B8A8F',
  '#16224A',
  '#3B2A7A',
  '#0E7490',
  '#2563EB',
  '#059669',
  '#D97706',
  '#BE123C',
];

export interface MyAppsSectionProps {
  strings: StringResources;
  apps: WebAppItem[];
  openAddTrigger?: number;
  onAddApp: (name: string, url: string, color: string, iconUrl?: string) => void;
  onUpdateApp: (id: string, name: string, url: string, color: string, iconUrl?: string) => void;
  onDeleteApp: (id: string) => void;
  onLaunchApp: (app: WebAppItem) => void;
}

interface MyAppsScreenProps extends MyAppsSectionProps {
  onOpenMenu: () => void;
}

export const MyAppsScreen: React.FC<MyAppsScreenProps> = ({
  strings,
  apps,
  openAddTrigger = 0,
  onAddApp,
  onUpdateApp,
  onDeleteApp,
  onLaunchApp,
  onOpenMenu,
}) => {
  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-32 animate-page-enter">
      <header className="flex items-start justify-between gap-3 mb-5">
        <div className="min-w-0">
          <h1 className="text-2xl sm:text-[28px] font-extrabold tracking-tight">
            {strings.myAppsTitle}
          </h1>
          <p className="mt-1 text-xs app-muted">{strings.webViewMenuHint}</p>
        </div>
        <button
          type="button"
          onClick={onOpenMenu}
          aria-label={strings.menuTitle}
          className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center shrink-0 soft-3d-card cursor-pointer helper-press"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>
      <MyAppsSection
        strings={strings}
        apps={apps}
        openAddTrigger={openAddTrigger}
        onAddApp={onAddApp}
        onUpdateApp={onUpdateApp}
        onDeleteApp={onDeleteApp}
        onLaunchApp={onLaunchApp}
      />
    </div>
  );
};

export const MyAppsSection: React.FC<MyAppsSectionProps> = ({
  strings,
  apps,
  openAddTrigger = 0,
  onAddApp,
  onUpdateApp,
  onDeleteApp,
  onLaunchApp,
}) => {
  const [modalOpen, setModalOpen] = useState(false);
  const [editingApp, setEditingApp] = useState<WebAppItem | null>(null);
  const [nameInput, setNameInput] = useState('');
  const [urlInput, setUrlInput] = useState('');
  const [colorInput, setColorInput] = useState(ICON_COLORS[0]);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [menuApp, setMenuApp] = useState<WebAppItem | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<WebAppItem | null>(null);
  const [pinHelpApp, setPinHelpApp] = useState<WebAppItem | null>(null);
  const [brokenIcons, setBrokenIcons] = useState<Record<string, boolean>>({});
  const [deferredInstallPrompt, setDeferredInstallPrompt] = useState<{
    prompt: () => Promise<void>;
    userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
  } | null>(null);
  const longPressTimer = useRef<number | null>(null);

  useEffect(() => {
    const handler = (e: Event) => {
      e.preventDefault();
      setDeferredInstallPrompt(
        e as unknown as {
          prompt: () => Promise<void>;
          userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
        }
      );
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  useEffect(() => {
    if (openAddTrigger > 0) {
      openAddModal();
    }
  }, [openAddTrigger]);

  const openAddModal = () => {
    setEditingApp(null);
    setNameInput('');
    setUrlInput('');
    setColorInput(ICON_COLORS[0]);
    setFormError(null);
    setModalOpen(true);
  };

  const openEditModal = (app: WebAppItem) => {
    setMenuApp(null);
    setEditingApp(app);
    setNameInput(app.name);
    setUrlInput(app.url);
    setColorInput(app.color);
    setFormError(null);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanName = nameInput.trim();
    const normalizedUrl = normalizeWebAppUrl(urlInput);
    if (!cleanName || !normalizedUrl) {
      setFormError(strings.invalidUrlError);
      return;
    }

    setSaving(true);
    let resolvedIcon: string | undefined = editingApp?.iconUrl;
    try {
      const res = await fetch(`/api/site-icon?url=${encodeURIComponent(normalizedUrl)}`);
      if (res.ok) {
        const data = await res.json();
        if (typeof data?.iconUrl === 'string' && data.iconUrl.startsWith('http')) {
          resolvedIcon = data.iconUrl;
        }
      }
    } catch {
      resolvedIcon = getFaviconUrl(normalizedUrl) || undefined;
    }
    setSaving(false);

    if (editingApp) {
      onUpdateApp(editingApp.id, cleanName, normalizedUrl, colorInput, resolvedIcon);
    } else {
      onAddApp(cleanName, normalizedUrl, colorInput, resolvedIcon);
    }
    setBrokenIcons((prev) => ({ ...prev, [editingApp?.id || '']: false }));
    setModalOpen(false);
  };

  const startLongPress = (app: WebAppItem) => {
    if (longPressTimer.current) window.clearTimeout(longPressTimer.current);
    longPressTimer.current = window.setTimeout(() => {
      setMenuApp(app);
    }, 520);
  };

  const clearLongPress = () => {
    if (longPressTimer.current) {
      window.clearTimeout(longPressTimer.current);
      longPressTimer.current = null;
    }
  };

  return (
    <section>
      <div className="flex items-center justify-between gap-3">
        <div className="min-w-0">
          <h2 className="text-base sm:text-lg font-extrabold tracking-tight">
            {strings.myAppsTitle}
          </h2>
          <p className="text-[11px] app-muted truncate">{strings.webViewMenuHint}</p>
        </div>
        <button
          type="button"
          onClick={openAddModal}
          className="min-h-[40px] px-3.5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center gap-1.5 shadow-lg cursor-pointer helper-press whitespace-nowrap shrink-0"
        >
          <Plus className="w-4 h-4" strokeWidth={2.5} />
          <span>{strings.addAppBtn}</span>
        </button>
      </div>

      {apps.length === 0 ? (
        <div className="mt-3 rounded-3xl app-card border p-6 sm:p-8 text-center soft-3d-card">
          <div className="w-12 h-12 mx-auto rounded-2xl app-accent-soft flex items-center justify-center">
            <Globe className="w-6 h-6" />
          </div>
          <h3 className="mt-3 text-base font-bold">{strings.emptyMyAppsTitle}</h3>
          <p className="mt-1.5 text-xs app-muted leading-relaxed max-w-sm mx-auto">{strings.emptyMyAppsBody}</p>
          <button
            type="button"
            onClick={openAddModal}
            className="mt-4 min-h-[42px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold inline-flex items-center gap-2 cursor-pointer helper-press"
          >
            <Plus className="w-4 h-4" strokeWidth={2.5} />
            {strings.addAppBtn}
          </button>
        </div>
      ) : (
        <div className="mt-4 grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 gap-3 sm:gap-4">
          {apps.map((app) => {
            const logoSrc = app.iconUrl || getFaviconUrl(app.url);
            const showLogo = logoSrc && !brokenIcons[app.id];
            const initial = app.name.trim().charAt(0).toUpperCase() || 'A';
            return (
              <div
                key={app.id}
                className="relative group flex flex-col items-center rounded-3xl app-card border p-3.5 soft-3d-card"
                onContextMenu={(e) => {
                  e.preventDefault();
                  setMenuApp(app);
                }}
                onPointerDown={() => startLongPress(app)}
                onPointerUp={clearLongPress}
                onPointerLeave={clearLongPress}
              >
                <button
                  type="button"
                  onClick={() => setMenuApp(app)}
                  aria-label={`${app.name} options`}
                  className="absolute top-1.5 right-1.5 w-8 h-8 rounded-full flex items-center justify-center app-muted hover:bg-white/10 cursor-pointer helper-press"
                >
                  <MoreVertical className="w-4 h-4" />
                </button>

                <button
                  type="button"
                  onClick={() => onLaunchApp(app)}
                  className="mt-2 flex flex-col items-center w-full cursor-pointer helper-press"
                >
                  <div
                    className="w-16 h-16 rounded-[20px] flex items-center justify-center text-white text-2xl font-extrabold shadow-lg overflow-hidden"
                    style={{ backgroundColor: showLogo ? '#FFFFFF' : app.color }}
                  >
                    {showLogo ? (
                      <img
                        src={logoSrc}
                        alt={app.name}
                        referrerPolicy="no-referrer"
                        onError={() =>
                          setBrokenIcons((prev) => ({ ...prev, [app.id]: true }))
                        }
                        className="w-full h-full object-contain p-1.5"
                      />
                    ) : (
                      initial
                    )}
                  </div>
                  <span className="mt-3 text-xs sm:text-sm font-bold truncate w-full text-center">
                    {app.name}
                  </span>
                  <span className="mt-0.5 text-[11px] app-muted truncate w-full text-center">
                    {getHostLabel(app.url)}
                  </span>
                </button>
              </div>
            );
          })}
        </div>
      )}

      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setModalOpen(false)}
        >
          <form
            onSubmit={handleSave}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl app-card border p-6 soft-3d-card animate-page-enter"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold">
                {editingApp ? strings.editAppTitle : strings.addAppModalTitle}
              </h2>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                aria-label={strings.close}
                className="w-10 h-10 rounded-2xl flex items-center justify-center app-muted cursor-pointer helper-press"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-5 space-y-4">
              <div>
                <label className="block text-xs font-semibold app-muted mb-1.5">
                  {strings.appNameLabel}
                </label>
                <input
                  type="text"
                  required
                  value={nameInput}
                  onChange={(e) => setNameInput(e.target.value)}
                  placeholder={strings.appNamePlaceholder}
                  className="w-full min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold app-muted mb-1.5">
                  {strings.appUrlLabel}
                </label>
                <input
                  type="text"
                  inputMode="url"
                  required
                  value={urlInput}
                  onChange={(e) => {
                    setUrlInput(e.target.value);
                    setFormError(null);
                  }}
                  placeholder={strings.appUrlPlaceholder}
                  className="w-full min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold app-muted mb-2">
                  {strings.appColorLabel}
                </label>
                <div className="flex flex-wrap gap-2.5">
                  {ICON_COLORS.map((hex) => (
                    <button
                      key={hex}
                      type="button"
                      onClick={() => setColorInput(hex)}
                      aria-label={hex}
                      className={`w-9 h-9 rounded-2xl cursor-pointer helper-press ${
                        colorInput === hex
                          ? 'scale-110 ring-2 ring-offset-2 ring-[#147D83] dark:ring-[#7FF0E8] ring-offset-[var(--app-card)]'
                          : 'opacity-85 hover:opacity-100'
                      }`}
                      style={{ backgroundColor: hex }}
                    />
                  ))}
                </div>
              </div>

              {formError && <p className="text-xs font-medium text-rose-500">{formError}</p>}
            </div>

            <div className="mt-6 flex items-center justify-end gap-3">
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold app-muted cursor-pointer helper-press"
              >
                {strings.cancel}
              </button>
              <button
                type="submit"
                disabled={saving}
                className="min-h-[44px] px-6 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold cursor-pointer helper-press disabled:opacity-60"
              >
                {saving ? strings.fetchingLogo : strings.saveApp}
              </button>
            </div>
          </form>
        </div>
      )}

      {menuApp && (
        <div
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setMenuApp(null)}
        >
          <div
            className="w-full max-w-sm rounded-3xl app-card border p-3 soft-3d-card animate-page-enter"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="px-4 py-3 border-b border-[var(--app-border)]">
              <h3 className="text-base font-bold truncate">{menuApp.name}</h3>
              <p className="text-xs app-muted truncate">{menuApp.url}</p>
            </div>
            <div className="py-1.5 space-y-1">
              <button
                type="button"
                onClick={() => openEditModal(menuApp)}
                className="w-full min-h-[46px] px-4 rounded-2xl hover:bg-white/8 text-sm font-semibold flex items-center gap-3 cursor-pointer helper-press"
              >
                <Pencil className="w-4 h-4 app-accent-text" />
                {strings.editAction}
              </button>
              <button
                type="button"
                onClick={async () => {
                  const target = menuApp;
                  setMenuApp(null);
                  if (deferredInstallPrompt) {
                    try {
                      await deferredInstallPrompt.prompt();
                      await deferredInstallPrompt.userChoice;
                      setDeferredInstallPrompt(null);
                      return;
                    } catch {
                      // Fall through to instructions dialog
                    }
                  }
                  setPinHelpApp(target);
                }}
                className="w-full min-h-[46px] px-4 rounded-2xl hover:bg-white/8 text-sm font-semibold flex items-center gap-3 cursor-pointer helper-press"
              >
                <Smartphone className="w-4 h-4 app-accent-text" />
                {strings.addToHomeScreen}
              </button>
              <button
                type="button"
                onClick={() => {
                  setDeleteTarget(menuApp);
                  setMenuApp(null);
                }}
                className="w-full min-h-[46px] px-4 rounded-2xl hover:bg-rose-500/10 text-sm font-semibold text-rose-500 flex items-center gap-3 cursor-pointer helper-press"
              >
                <Trash2 className="w-4 h-4" />
                {strings.deleteAction}
              </button>
            </div>
          </div>
        </div>
      )}

      {pinHelpApp && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setPinHelpApp(null)}
        >
          <div
            className="w-full max-w-sm rounded-3xl app-card border p-6 soft-3d-card animate-page-enter"
            onClick={(e) => e.stopPropagation()}
          >
            <h2 className="text-lg font-bold">{strings.homeScreenInstructionsTitle}</h2>
            <p className="mt-2.5 text-sm leading-relaxed app-muted">
              {strings.homeScreenInstructionsBody}
            </p>
            <div className="mt-5 flex flex-wrap items-center justify-end gap-2">
              <a
                href={`/?launch_app=${encodeURIComponent(pinHelpApp.id)}`}
                target="_blank"
                rel="noopener noreferrer"
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold app-accent-text flex items-center"
              >
                {strings.actionOpen}
              </a>
              <a
                href={pinHelpApp.url}
                target="_blank"
                rel="noopener noreferrer"
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold app-muted flex items-center"
              >
                {strings.openInBrowserTab}
              </a>
              <button
                type="button"
                onClick={() => setPinHelpApp(null)}
                className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold cursor-pointer helper-press"
              >
                {strings.close}
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={strings.deleteAppTitle}
        body={strings.deleteAppBody}
        confirmLabel={strings.confirmDelete}
        cancelLabel={strings.cancel}
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) onDeleteApp(deleteTarget.id);
          setDeleteTarget(null);
        }}
      />
    </section>
  );
};
