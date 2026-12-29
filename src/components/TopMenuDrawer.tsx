import React, { useEffect } from 'react';
import {
  Cloud,
  Download,
  Home,
  LayoutGrid,
  LogOut,
  RefreshCw,
  Settings,
  Shield,
  Sparkles,
  StickyNote,
  X,
} from 'lucide-react';
import { User } from 'firebase/auth';
import { ROBOT_ICON_PATH, TabId } from '../types/app';
import { StringResources } from '../i18n/strings';

interface TopMenuDrawerProps {
  open: boolean;
  onClose: () => void;
  strings: StringResources;
  user: User | null;
  activeTab: TabId;
  onNavigate: (tab: TabId) => void;
  onSwitchAccount: () => void;
  onSignOut: () => void;
  onDownloadAndroidZip: () => void;
}

export const TopMenuDrawer: React.FC<TopMenuDrawerProps> = ({
  open,
  onClose,
  strings,
  user,
  activeTab,
  onNavigate,
  onSwitchAccount,
  onSignOut,
  onDownloadAndroidZip,
}) => {
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  const navItems: Array<{ id: TabId; label: string; icon: React.ReactNode }> = [
    { id: 'home', label: strings.navHome, icon: <Home className="w-4 h-4" /> },
    { id: 'downloads', label: strings.navDownloads, icon: <Download className="w-4 h-4" /> },
    { id: 'aihub', label: strings.navAiHub, icon: <Sparkles className="w-4 h-4" /> },
    { id: 'notebook', label: strings.navNotebook, icon: <StickyNote className="w-4 h-4" /> },
    { id: 'myapps', label: strings.navMyApps, icon: <LayoutGrid className="w-4 h-4" /> },
    { id: 'vpn', label: strings.navVpn, icon: <Shield className="w-4 h-4" /> },
    { id: 'settings', label: strings.menuOpenSettings, icon: <Settings className="w-4 h-4" /> },
  ];

  return (
    <div
      className="fixed inset-0 z-50 flex justify-end bg-black/55 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label={strings.menuTitle}
      onClick={onClose}
    >
      <aside
        className="w-[82%] max-w-[320px] h-full app-card border-l p-5 flex flex-col justify-between animate-drawer-slide shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-2xl overflow-hidden shrink-0">
                <img src={ROBOT_ICON_PATH} alt={strings.appName} className="w-full h-full object-cover" />
              </div>
              <div className="min-w-0">
                <h2 className="text-base font-extrabold truncate">{strings.appName}</h2>
                <p className="text-[11px] app-muted flex items-center gap-1">
                  <Cloud className="w-3 h-3 app-accent-text" />
                  <span>{strings.menuCloudSynced}</span>
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label={strings.close}
              className="w-10 h-10 rounded-2xl flex items-center justify-center app-muted hover:bg-white/10 cursor-pointer helper-press"
            >
              <X className="w-5 h-5" />
            </button>
          </div>

          <div className="mt-6">
            <p className="px-3 text-[11px] font-bold app-muted mb-2">{strings.menuTools}</p>
            <nav className="space-y-1">
              {navItems.map((item) => {
                const selected = activeTab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      onNavigate(item.id);
                      onClose();
                    }}
                    className={`w-full min-h-[46px] px-3.5 rounded-2xl flex items-center gap-3 text-sm font-semibold transition-colors cursor-pointer helper-press ${
                      selected
                        ? 'app-accent-soft'
                        : 'hover:bg-black/5 dark:hover:bg-white/8'
                    }`}
                  >
                    <span className={selected ? 'app-accent-text' : 'app-muted'}>
                      {item.icon}
                    </span>
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </nav>
          </div>

          <div className="mt-6 pt-4 border-t border-[var(--app-border)]">
            <button
              type="button"
              onClick={() => {
                onDownloadAndroidZip();
                onClose();
              }}
              className="w-full min-h-[44px] px-3.5 rounded-2xl app-accent-soft text-xs font-bold flex items-center gap-2.5 cursor-pointer helper-press"
            >
              <Download className="w-4 h-4" />
              <span>{strings.menuAndroidZip}</span>
            </button>
          </div>
        </div>

        {/* Account footer */}
        {user && (
          <div className="pt-4 border-t border-[var(--app-border)]">
            <div className="flex items-center gap-3 px-1">
              {user.photoURL ? (
                <img
                  src={user.photoURL}
                  alt={user.displayName || user.email || 'Account'}
                  referrerPolicy="no-referrer"
                  className="w-10 h-10 rounded-full object-cover shrink-0 border border-[var(--app-border)]"
                />
              ) : (
                <div className="w-10 h-10 rounded-full app-accent-soft flex items-center justify-center text-sm font-bold shrink-0">
                  {(user.displayName || user.email || 'U').charAt(0).toUpperCase()}
                </div>
              )}
              <div className="min-w-0 flex-1">
                <p className="text-xs font-bold truncate">{user.displayName || strings.menuAccount}</p>
                <p className="text-[11px] app-muted truncate">{user.email}</p>
              </div>
            </div>
            <div className="mt-3 flex flex-col gap-1.5">
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onSwitchAccount();
                }}
                className="w-full min-h-[42px] px-3.5 rounded-2xl app-accent-soft text-xs font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
              >
                <RefreshCw className="w-4 h-4" />
                <span>{strings.menuSwitchAccount}</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onSignOut();
                }}
                className="w-full min-h-[42px] px-3.5 rounded-2xl text-rose-500 hover:bg-rose-500/10 text-xs font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
              >
                <LogOut className="w-4 h-4" />
                <span>{strings.menuSignOut}</span>
              </button>
            </div>
          </div>
        )}
      </aside>
    </div>
  );
};
