import React, { useEffect, useState } from 'react';
import {
  AudioLines,
  CheckCircle2,
  ExternalLink,
  FileText,
  Languages,
  LogOut,
  Menu,
  Plus,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { AiServiceDefinition, AiServiceId } from '../../types/app';
import { StringResources } from '../../i18n/strings';
import { getFaviconUrl, normalizeWebAppUrl } from '../../utils/format';
import { loadAiLogoCache, saveAiLogoCache } from '../../utils/storage';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { LiveTranslatePanel } from './LiveTranslatePanel';
import { AnalyzeDocsPanel } from './AnalyzeDocsPanel';
import { TranscribeAudioPanel } from './TranscribeAudioPanel';

interface AiHubScreenProps {
  strings: StringResources;
  services: AiServiceDefinition[];
  sessions: Record<AiServiceId, boolean>;
  onOpenService: (service: AiServiceDefinition) => void;
  onLogoutService: (service: AiServiceDefinition) => void;
  onAddCustomAi: (name: string, url: string, iconUrl?: string) => void;
  onDeleteCustomAi: (id: string) => void;
  onOpenMenu: () => void;
  onShowToast: (msg: string) => void;
}

function AiBrandMark({ id, name }: { id: AiServiceId; name: string }) {
  switch (id) {
    case 'chatgpt':
      return (
        <svg viewBox="0 0 24 24" className="w-7 h-7" fill="none" stroke="currentColor" strokeWidth="1.9">
          <path d="M12 3a4.5 4.5 0 0 1 4.1 2.65A4.5 4.5 0 0 1 19.6 10a4.5 4.5 0 0 1-1.35 5.4A4.5 4.5 0 0 1 12 21a4.5 4.5 0 0 1-4.1-2.65A4.5 4.5 0 0 1 4.4 14a4.5 4.5 0 0 1 1.35-5.4A4.5 4.5 0 0 1 12 3Z" />
          <circle cx="12" cy="12" r="2.6" fill="currentColor" stroke="none" />
        </svg>
      );
    case 'claude':
      return (
        <svg viewBox="0 0 24 24" className="w-7 h-7" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round">
          <path d="M12 3v18M3 12h18M5.6 5.6l12.8 12.8M18.4 5.6 5.6 18.4" />
        </svg>
      );
    case 'perplexity':
      return (
        <svg viewBox="0 0 24 24" className="w-7 h-7" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinejoin="round">
          <path d="M12 3v18M5 8h14v8H5zM5 4l7 4 7-4M5 20l7-4 7 4" />
        </svg>
      );
    case 'gemini':
      return (
        <svg viewBox="0 0 24 24" className="w-7 h-7" fill="currentColor">
          <path d="M12 2c.6 5.4 4.6 9.4 10 10-5.4.6-9.4 4.6-10 10-.6-5.4-4.6-9.4-10-10 5.4-.6 9.4-4.6 10-10Z" />
        </svg>
      );
    case 'notebooklm':
      return (
        <svg viewBox="0 0 24 24" className="w-7 h-7" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
          <path d="M4 17c0-4.4 3.6-8 8-8s8 3.6 8 8" />
          <path d="M7.5 17c0-2.5 2-4.5 4.5-4.5s4.5 2 4.5 4.5" />
          <path d="M10.5 17a1.5 1.5 0 0 1 3 0" />
        </svg>
      );
    default: {
      const initial = name.trim().charAt(0).toUpperCase();
      return initial ? (
        <span className="text-xl font-extrabold">{initial}</span>
      ) : (
        <Sparkles className="w-6 h-6" />
      );
    }
  }
}

export const AiHubScreen: React.FC<AiHubScreenProps> = ({
  strings,
  services,
  sessions,
  onOpenService,
  onLogoutService,
  onAddCustomAi,
  onDeleteCustomAi,
  onOpenMenu,
  onShowToast,
}) => {
  const [activeTool, setActiveTool] = useState<'shortcuts' | 'translate' | 'docs' | 'transcribe'>(
    'shortcuts'
  );
  const [pulseId, setPulseId] = useState<AiServiceId | null>(null);
  const [logoCache, setLogoCache] = useState<Record<string, string>>(() => loadAiLogoCache());
  // Tracks fallback stage per service: 0 = primary fetched logo, 1 = google s2 favicon, 2 = inline vector mark
  const [logoStage, setLogoStage] = useState<Record<string, number>>({});

  const [addModalOpen, setAddModalOpen] = useState(false);
  const [nameInput, setNameInput] = useState('');
  const [urlInput, setUrlInput] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<AiServiceDefinition | null>(null);

  // Automatically fetch real main logos for built-in & custom AI services
  useEffect(() => {
    let cancelled = false;
    const missing = services.filter((svc) => !svc.iconUrl && !logoCache[svc.id]);
    if (missing.length === 0) return;

    const fetchLogos = async () => {
      const updates: Record<string, string> = {};
      await Promise.all(
        missing.map(async (svc) => {
          try {
            const res = await fetch(`/api/site-icon?url=${encodeURIComponent(svc.url)}`);
            if (!res.ok) return;
            const data = await res.json();
            if (typeof data?.iconUrl === 'string' && data.iconUrl.startsWith('http')) {
              updates[svc.id] = data.iconUrl;
            }
          } catch {
            // Leave empty so stage fallback uses favicon/vector
          }
        })
      );

      if (!cancelled && Object.keys(updates).length > 0) {
        setLogoCache((prev) => {
          const next = { ...prev, ...updates };
          saveAiLogoCache(next);
          return next;
        });
      }
    };

    fetchLogos();
    return () => {
      cancelled = true;
    };
  }, [services, logoCache]);

  const handleSaveCustomAi = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanName = nameInput.trim();
    const normalizedUrl = normalizeWebAppUrl(urlInput);
    if (!cleanName || !normalizedUrl) {
      setFormError(strings.invalidUrlError);
      return;
    }

    setSaving(true);
    setFormError(null);
    let resolvedIcon: string | undefined;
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

    onAddCustomAi(cleanName, normalizedUrl, resolvedIcon);
    setNameInput('');
    setUrlInput('');
    setAddModalOpen(false);
  };

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
      <header className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h1 className="text-2xl sm:text-[28px] font-extrabold tracking-tight">
            {strings.aiHubTitle}
          </h1>
          <p className="mt-1 text-xs sm:text-sm app-muted max-w-xl leading-relaxed">
            {strings.aiHubSubtitle}
          </p>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          {activeTool === 'shortcuts' && (
            <button
              type="button"
              onClick={() => {
                setNameInput('');
                setUrlInput('');
                setFormError(null);
                setAddModalOpen(true);
              }}
              className="min-h-[42px] px-3.5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs sm:text-sm font-bold flex items-center gap-1.5 shadow-lg cursor-pointer helper-press whitespace-nowrap"
            >
              <Plus className="w-4 h-4" strokeWidth={2.5} />
              <span>{strings.aiAddBtn}</span>
            </button>
          )}
          <button
            type="button"
            onClick={onOpenMenu}
            aria-label={strings.menuTitle}
            className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center shrink-0 soft-3d-card cursor-pointer helper-press"
          >
            <Menu className="w-5 h-5" />
          </button>
        </div>
      </header>

      <nav
        aria-label="AI Studio tools"
        className="mt-5 grid grid-cols-2 sm:grid-cols-4 gap-2"
      >
        {(
          [
            { id: 'shortcuts', label: strings.aiShortcutsTab, Icon: Sparkles },
            { id: 'translate', label: strings.aiLiveTranslateTitle, Icon: Languages },
            { id: 'docs', label: strings.aiAnalyzeDocsTitle, Icon: FileText },
            { id: 'transcribe', label: strings.aiTranscribeTitle, Icon: AudioLines },
          ] as const
        ).map(({ id, label, Icon }) => {
          const isActive = activeTool === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => setActiveTool(id)}
              className={`min-h-[44px] px-3 py-2 rounded-2xl border text-xs font-bold flex items-center justify-center gap-2 cursor-pointer helper-press transition-colors ${
                isActive
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black border-transparent shadow-md'
                  : 'app-card border-[var(--app-border)] hover:border-[#147D83]/50 dark:hover:border-[#7FF0E8]/50'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{label}</span>
            </button>
          );
        })}
      </nav>

      {activeTool === 'translate' && (
        <LiveTranslatePanel strings={strings} onShowToast={onShowToast} />
      )}

      {activeTool === 'docs' && (
        <AnalyzeDocsPanel strings={strings} onShowToast={onShowToast} />
      )}

      {activeTool === 'transcribe' && (
        <TranscribeAudioPanel strings={strings} onShowToast={onShowToast} />
      )}

      {activeTool === 'shortcuts' && (
        <>
          <section className="mt-6">
            <h2 className="text-xs font-bold uppercase tracking-wider app-muted px-1 mb-3">
              {strings.aiBuiltInToolsHeading}
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3.5">
              {(
                [
                  {
                    id: 'translate',
                    title: strings.aiLiveTranslateTitle,
                    desc: strings.aiLiveTranslateDesc,
                    Icon: Languages,
                    accent: '#0E7490',
                  },
                  {
                    id: 'docs',
                    title: strings.aiAnalyzeDocsTitle,
                    desc: strings.aiAnalyzeDocsDesc,
                    Icon: FileText,
                    accent: '#1D4ED8',
                  },
                  {
                    id: 'transcribe',
                    title: strings.aiTranscribeTitle,
                    desc: strings.aiTranscribeDesc,
                    Icon: AudioLines,
                    accent: '#6D28D9',
                  },
                ] as const
              ).map(({ id, title, desc, Icon, accent }) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => setActiveTool(id)}
                  className="text-left rounded-3xl app-card border p-4 soft-3d-card flex items-start gap-3.5 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
                >
                  <div
                    className="w-11 h-11 rounded-2xl flex items-center justify-center text-white shrink-0 shadow-md"
                    style={{ backgroundColor: accent }}
                  >
                    <Icon className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <div className="text-sm font-extrabold tracking-tight">{title}</div>
                    <p className="mt-1 text-xs app-muted leading-relaxed line-clamp-2">{desc}</p>
                  </div>
                </button>
              ))}
            </div>
          </section>

          <div className="mt-6 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {services.map((service) => {
          const isSignedIn = Boolean(sessions[service.id]);
          const stage = logoStage[service.id] ?? 0;
          const primaryLogo = service.iconUrl || logoCache[service.id];
          const faviconLogo = getFaviconUrl(service.url);
          const resolvedSrc =
            stage === 0 ? primaryLogo || faviconLogo || '' : stage === 1 ? faviconLogo || '' : '';
          const showImg = Boolean(resolvedSrc) && stage < 2;

          return (
            <article
              key={service.id}
              className="relative rounded-3xl app-card border p-5 soft-3d-card flex flex-col justify-between min-h-[176px] overflow-hidden"
            >
              {pulseId === service.id && (
                <span
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-0 rounded-3xl border-2 border-[#7FF0E8]/70 tap-ring-burst"
                />
              )}

              <div>
                <div className="flex items-center justify-between gap-3">
                  <div
                    className="w-13 h-13 rounded-2xl flex items-center justify-center text-white shadow-lg overflow-hidden shrink-0 border border-black/5 dark:border-white/10"
                    style={{
                      backgroundColor: showImg ? '#FFFFFF' : service.accentHex,
                    }}
                  >
                    {showImg ? (
                      <img
                        src={resolvedSrc}
                        alt={service.name}
                        referrerPolicy="no-referrer"
                        onError={() => {
                          setLogoStage((prev) => ({
                            ...prev,
                            [service.id]:
                              stage === 0 && primaryLogo && faviconLogo && primaryLogo !== faviconLogo
                                ? 1
                                : 2,
                          }));
                        }}
                        className="w-full h-full object-contain p-1.5"
                      />
                    ) : (
                      <AiBrandMark id={service.id} name={service.name} />
                    )}
                  </div>

                  <div className="flex items-center gap-1.5 min-w-0">
                    <span className="text-[11px] font-semibold app-muted flex items-center gap-1 whitespace-nowrap">
                      {isSignedIn ? (
                        <>
                          <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500 shrink-0" />
                          <span className="text-emerald-600 dark:text-emerald-400">
                            {strings.aiStatusSignedIn}
                          </span>
                        </>
                      ) : (
                        <span>{strings.aiStatusReady}</span>
                      )}
                    </span>
                    {service.isCustom && (
                      <button
                        type="button"
                        onClick={() => setDeleteTarget(service)}
                        aria-label={`${strings.deleteAction} ${service.name}`}
                        className="w-8 h-8 rounded-xl flex items-center justify-center app-muted hover:bg-rose-500/12 hover:text-rose-500 cursor-pointer helper-press shrink-0"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    )}
                  </div>
                </div>

                <h2 className="mt-4 text-lg font-extrabold tracking-tight truncate">
                  {service.name}
                </h2>
                <p className="text-xs app-muted font-mono truncate">{service.domain}</p>
              </div>

              <div className="mt-5 flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setPulseId(service.id);
                    window.setTimeout(() => setPulseId((c) => (c === service.id ? null : c)), 420);
                    onOpenService(service);
                  }}
                  className="flex-1 min-h-[42px] px-4 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-1.5 cursor-pointer helper-press"
                >
                  <ExternalLink className="w-3.5 h-3.5" />
                  <span>{strings.aiOpen}</span>
                </button>
                <button
                  type="button"
                  onClick={() => onLogoutService(service)}
                  title={strings.aiLogout}
                  aria-label={`${strings.aiLogout} ${service.name}`}
                  className="min-h-[42px] px-3.5 rounded-2xl border border-[var(--app-border)] hover:bg-rose-500/10 hover:text-rose-500 text-xs font-semibold flex items-center justify-center gap-1.5 cursor-pointer helper-press"
                >
                  <LogOut className="w-3.5 h-3.5" />
                  <span>{strings.aiLogout}</span>
                </button>
              </div>
            </article>
            );
          })}
          </div>

          <p className="mt-6 text-xs app-muted leading-relaxed px-1">
            {strings.aiSessionNote}
          </p>
        </>
      )}

      {addModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setAddModalOpen(false)}
        >
          <form
            onSubmit={handleSaveCustomAi}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-3xl app-card border p-6 soft-3d-card animate-page-enter"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-bold">{strings.aiAddModalTitle}</h2>
              <button
                type="button"
                onClick={() => setAddModalOpen(false)}
                aria-label={strings.close}
                className="w-10 h-10 rounded-2xl flex items-center justify-center app-muted cursor-pointer helper-press"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-5 space-y-4">
              <div>
                <label className="block text-xs font-semibold app-muted mb-1.5">
                  {strings.aiNameLabel}
                </label>
                <input
                  type="text"
                  required
                  value={nameInput}
                  onChange={(e) => setNameInput(e.target.value)}
                  placeholder={strings.aiNamePlaceholder}
                  className="w-full min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold app-muted mb-1.5">
                  {strings.aiUrlLabel}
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
                  placeholder={strings.aiUrlPlaceholder}
                  className="w-full min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
                />
              </div>

              {formError && <p className="text-xs font-medium text-rose-500">{formError}</p>}
            </div>

            <div className="mt-6 flex items-center justify-end gap-3">
              <button
                type="button"
                onClick={() => setAddModalOpen(false)}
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

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={strings.aiRemoveTitle}
        body={strings.aiRemoveBody}
        confirmLabel={strings.confirmDelete}
        cancelLabel={strings.cancel}
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) onDeleteCustomAi(deleteTarget.id);
          setDeleteTarget(null);
        }}
      />
    </div>
  );
};
