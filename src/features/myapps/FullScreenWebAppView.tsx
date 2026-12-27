import React, { useEffect, useState } from 'react';
import { ArrowLeft, ExternalLink, LogOut, MoreVertical, RotateCw, X } from 'lucide-react';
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
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onExit();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onExit]);

  return (
    <div className="fixed inset-0 z-[90] bg-[#0C1230] flex flex-col">
      {/* Full-screen web frame with zero address bar and zero bottom bar */}
      <iframe
        key={reloadKey}
        src={app.url}
        title={app.name}
        className="w-full h-full border-0 bg-white flex-1"
        allow="camera; microphone; fullscreen; geolocation; clipboard-read; clipboard-write"
        referrerPolicy="no-referrer-when-downgrade"
      />

      {/* Discreet floating corner control pill so user can always navigate back or handle frame-blocked sites */}
      <div className="fixed top-3 right-3 z-[95] flex flex-col items-end">
        <button
          type="button"
          onClick={() => setMenuOpen((prev) => !prev)}
          aria-label={app.name}
          className="w-10 h-10 rounded-full bg-[#0C1230]/80 hover:bg-[#0C1230]/95 text-white backdrop-blur-md border border-white/25 shadow-lg flex items-center justify-center cursor-pointer"
        >
          {menuOpen ? <X className="w-4 h-4" /> : <MoreVertical className="w-4 h-4" />}
        </button>

        {menuOpen && (
          <div className="mt-2 w-64 rounded-2xl bg-[#17204A]/95 backdrop-blur-xl border border-white/15 p-2 shadow-2xl text-white">
            <div className="px-3 py-2 text-xs text-[#9FB0D4] truncate border-b border-white/10">
              {app.name}
            </div>
            <button
              type="button"
              onClick={onExit}
              className="mt-1 w-full min-h-[42px] px-3 rounded-xl hover:bg-white/10 text-sm font-medium flex items-center gap-2.5 cursor-pointer"
            >
              <ArrowLeft className="w-4 h-4 text-[#7FF0E8]" />
              {strings.webViewExit}
            </button>
            <button
              type="button"
              onClick={() => {
                setReloadKey((k) => k + 1);
                setMenuOpen(false);
              }}
              className="w-full min-h-[42px] px-3 rounded-xl hover:bg-white/10 text-sm font-medium flex items-center gap-2.5 cursor-pointer"
            >
              <RotateCw className="w-4 h-4 text-[#7FF0E8]" />
              {strings.webViewReload}
            </button>
            {onLogout && (
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  onLogout();
                }}
                className="w-full min-h-[42px] px-3 rounded-xl hover:bg-rose-500/20 text-sm font-medium text-rose-300 flex items-center gap-2.5 cursor-pointer"
              >
                <LogOut className="w-4 h-4" />
                {logoutLabel || strings.aiLogout}
              </button>
            )}
            <a
              href={app.url}
              target="_blank"
              rel="noopener noreferrer"
              className="w-full min-h-[42px] px-3 rounded-xl hover:bg-white/10 text-sm font-medium flex items-center gap-2.5"
            >
              <ExternalLink className="w-4 h-4 text-[#7FF0E8]" />
              {strings.openInBrowserTab}
            </a>
            <p className="mt-1 px-3 py-2 text-[11px] leading-snug text-[#9FB0D4] border-t border-white/10">
              {noteText || strings.webViewBlockedNote}
            </p>
          </div>
        )}
      </div>
    </div>
  );
};
