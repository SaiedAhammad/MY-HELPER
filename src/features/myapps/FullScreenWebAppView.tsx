import React, { useEffect, useState } from 'react';
import { ArrowLeft, ExternalLink, LogOut, RotateCw } from 'lucide-react';
import { WebAppItem } from '../../types/app';
import { StringResources } from '../../i18n/strings';

interface FullScreenWebAppViewProps {
  app: WebAppItem;
  strings: StringResources;
  onExit: () => void;
  onLogout?: () => void;
  logoutLabel?: string;
  noteText?: string;
}

export const FullScreenWebAppView: React.FC<FullScreenWebAppViewProps> = ({
  app,
  strings,
  onExit,
  onLogout,
  logoutLabel,
  noteText,
}) => {
  const [reloadKey, setReloadKey] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onExit();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onExit]);

  const hostLabel = (() => {
    try {
      return new URL(app.url).hostname.replace(/^www\./, '');
    } catch {
      return app.url;
    }
  })();

  return (
    <div className="fixed inset-0 z-[90] bg-[#0C1230] flex flex-col">
      {/* Compact non-overlapping top header so site buttons/menus are never covered */}
      <header className="h-12 shrink-0 px-2 flex items-center gap-1 bg-[#121B42] border-b border-white/10 text-white">
        <button
          type="button"
          onClick={onExit}
          aria-label={strings.webViewExit}
          className="w-9 h-9 rounded-xl hover:bg-white/10 flex items-center justify-center shrink-0 cursor-pointer"
        >
          <ArrowLeft className="w-4 h-4 text-[#7FF0E8]" />
        </button>

        <div className="min-w-0 flex-1 px-1">
          <div className="text-xs sm:text-sm font-bold truncate leading-tight">{app.name}</div>
          <div className="text-[10px] text-[#9FB0D4] truncate leading-tight">{hostLabel}</div>
        </div>

        <button
          type="button"
          onClick={() => {
            setLoading(true);
            setReloadKey((k) => k + 1);
          }}
          aria-label={strings.webViewReload}
          className="w-9 h-9 rounded-xl hover:bg-white/10 flex items-center justify-center shrink-0 cursor-pointer"
        >
          <RotateCw className={`w-4 h-4 text-[#7FF0E8] ${loading ? 'animate-spin' : ''}`} />
        </button>

        {onLogout && (
          <button
            type="button"
            onClick={onLogout}
            title={logoutLabel || strings.aiLogout}
            aria-label={logoutLabel || strings.aiLogout}
            className="w-9 h-9 rounded-xl hover:bg-rose-500/20 text-rose-300 flex items-center justify-center shrink-0 cursor-pointer"
          >
            <LogOut className="w-4 h-4" />
          </button>
        )}

        <a
          href={app.url}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={strings.openInBrowserTab}
          title={strings.openInBrowserTab}
          className="h-9 px-2.5 rounded-xl bg-[#7FF0E8]/15 hover:bg-[#7FF0E8]/25 text-[#7FF0E8] text-xs font-semibold flex items-center gap-1.5 shrink-0"
        >
          <ExternalLink className="w-3.5 h-3.5" />
          <span className="hidden sm:inline">{strings.openInBrowserTab}</span>
        </a>
      </header>

      {/* Brief subtle hint bar for sites that block embedded browser frames */}
      <div className="px-3 py-1.5 bg-[#0C1230] border-b border-white/10 text-[11px] text-[#9FB0D4] text-center truncate">
        {noteText || strings.webViewBlockedNote}
      </div>

      <iframe
        key={reloadKey}
        src={app.url}
        title={app.name}
        onLoad={() => setLoading(false)}
        className="w-full h-full border-0 bg-white flex-1"
        allow="camera; microphone; fullscreen; geolocation; clipboard-read; clipboard-write"
        referrerPolicy="no-referrer-when-downgrade"
      />
    </div>
  );
};
