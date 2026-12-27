import React, { useState } from 'react';
import { CheckCircle2, ExternalLink, LogOut, Menu } from 'lucide-react';
import { AI_HUB_SERVICES, AiServiceId } from '../../types/app';
import { StringResources } from '../../i18n/strings';

interface AiHubScreenProps {
  strings: StringResources;
  sessions: Record<AiServiceId, boolean>;
  onOpenService: (serviceId: AiServiceId) => void;
  onLogoutService: (serviceId: AiServiceId) => void;
  onOpenMenu: () => void;
}

function AiBrandMark({ id }: { id: AiServiceId }) {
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
  }
}

export const AiHubScreen: React.FC<AiHubScreenProps> = ({
  strings,
  sessions,
  onOpenService,
  onLogoutService,
  onOpenMenu,
}) => {
  const [pulseId, setPulseId] = useState<AiServiceId | null>(null);

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-32 animate-page-enter">
      <header className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-[28px] font-extrabold tracking-tight">
            {strings.aiHubTitle}
          </h1>
          <p className="mt-1 text-xs sm:text-sm app-muted max-w-xl leading-relaxed">
            {strings.aiHubSubtitle}
          </p>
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

      <div className="mt-6 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {AI_HUB_SERVICES.map((service) => {
          const isSignedIn = Boolean(sessions[service.id]);
          return (
            <article
              key={service.id}
              className="relative rounded-3xl app-card border p-5 soft-3d-card flex flex-col justify-between min-h-[172px] overflow-hidden"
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
                    className="w-13 h-13 rounded-2xl flex items-center justify-center text-white shadow-lg"
                    style={{
                      backgroundColor: service.accentHex,
                      color: service.id === 'notebooklm' ? '#0C1230' : '#FFFFFF',
                    }}
                  >
                    <AiBrandMark id={service.id} />
                  </div>

                  <span className="text-[11px] font-semibold app-muted flex items-center gap-1">
                    {isSignedIn ? (
                      <>
                        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />
                        <span className="text-emerald-600 dark:text-emerald-400">
                          {strings.aiStatusSignedIn}
                        </span>
                      </>
                    ) : (
                      <span>{strings.aiStatusReady}</span>
                    )}
                  </span>
                </div>

                <h2 className="mt-4 text-lg font-extrabold tracking-tight">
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
                    onOpenService(service.id);
                  }}
                  className="flex-1 min-h-[42px] px-4 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-1.5 cursor-pointer helper-press"
                >
                  <ExternalLink className="w-3.5 h-3.5" />
                  <span>{strings.aiOpen}</span>
                </button>
                <button
                  type="button"
                  onClick={() => onLogoutService(service.id)}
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
    </div>
  );
};
