import React from 'react';
import {
  Download,
  Menu,
  RefreshCw,
  Settings,
  Shield,
  Sparkles,
  StickyNote,
} from 'lucide-react';
import { TabId, WebAppItem } from '../../types/app';
import { StringResources } from '../../i18n/strings';
import { RobotAvatar } from '../../components/RobotAvatar';
import { MyAppsSection } from '../myapps/MyAppsScreen';

interface HomeScreenProps {
  strings: StringResources;
  webApps: WebAppItem[];
  activeDownloadsCount: number;
  onAddApp: (name: string, url: string, color: string, iconUrl?: string) => void;
  onUpdateApp: (id: string, name: string, url: string, color: string, iconUrl?: string) => void;
  onDeleteApp: (id: string) => void;
  onLaunchApp: (app: WebAppItem) => void;
  onNavigateTab: (tab: TabId) => void;
  onCheckUpdates: () => void;
  onOpenMenu: () => void;
  onOpenSettings: () => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  strings,
  webApps,
  activeDownloadsCount,
  onAddApp,
  onUpdateApp,
  onDeleteApp,
  onLaunchApp,
  onNavigateTab,
  onCheckUpdates,
  onOpenMenu,
  onOpenSettings,
}) => {
  const tools = [
    {
      id: 'downloads',
      title: strings.navDownloads,
      desc: strings.toolDownloadsDesc,
      icon: Download,
      accent: '#0E7490',
      badge: activeDownloadsCount > 0 ? String(activeDownloadsCount) : undefined,
      onClick: () => onNavigateTab('downloads'),
    },
    {
      id: 'aihub',
      title: strings.navAiHub,
      desc: strings.toolAiHubDesc,
      icon: Sparkles,
      accent: '#4F46E5',
      onClick: () => onNavigateTab('aihub'),
    },
    {
      id: 'notebook',
      title: strings.navNotebookShort,
      desc: strings.toolNotesDesc,
      icon: StickyNote,
      accent: '#D97706',
      onClick: () => onNavigateTab('notebook'),
    },
    {
      id: 'vpn',
      title: strings.navVpn,
      desc: strings.toolVpnDesc,
      icon: Shield,
      accent: '#059669',
      onClick: () => onNavigateTab('vpn'),
    },
    {
      id: 'updates',
      title: strings.toolCheckUpdates,
      desc: strings.toolCheckUpdatesDesc,
      icon: RefreshCw,
      accent: '#0284C7',
      onClick: onCheckUpdates,
    },
    {
      id: 'settings',
      title: strings.navSettings,
      desc: strings.toolSettingsDesc,
      icon: Settings,
      accent: '#475569',
      onClick: onOpenSettings,
    },
  ];

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
      <header className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <RobotAvatar
            alt={strings.appName}
            isWorking={activeDownloadsCount > 0}
            className="w-11 h-11 rounded-2xl"
          />
          <h1 className="text-2xl sm:text-[26px] font-extrabold tracking-tight truncate">
            {strings.appName}
          </h1>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label={strings.navSettings}
            className="min-h-[42px] px-3 rounded-2xl app-card border flex items-center gap-1.5 text-xs font-semibold soft-3d-card cursor-pointer helper-press whitespace-nowrap"
          >
            <Settings className="w-4 h-4 app-accent-text shrink-0" />
            <span>{strings.navSettings}</span>
          </button>
          <button
            type="button"
            onClick={onOpenMenu}
            aria-label={strings.menuTitle}
            className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press"
          >
            <Menu className="w-5 h-5" />
          </button>
        </div>
      </header>

      {/* Embedded My Apps */}
      <div className="mt-6">
        <MyAppsSection
          strings={strings}
          apps={webApps}
          onAddApp={onAddApp}
          onUpdateApp={onUpdateApp}
          onDeleteApp={onDeleteApp}
          onLaunchApp={onLaunchApp}
        />
      </div>

      {/* All Tools Hub */}
      <section className="mt-8">
        <h2 className="text-base sm:text-lg font-extrabold tracking-tight px-0.5 mb-3">
          {strings.allToolsHeading}
        </h2>
        <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
          {tools.map((tool) => {
            const Icon = tool.icon;
            return (
              <button
                key={tool.id}
                type="button"
                onClick={tool.onClick}
                className="text-left rounded-3xl app-card border p-4 soft-3d-card flex flex-col justify-between gap-3 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
              >
                <div className="flex items-center justify-between gap-2 w-full">
                  <div
                    className="w-10 h-10 rounded-2xl flex items-center justify-center shrink-0"
                    style={{ backgroundColor: `${tool.accent}24`, color: tool.accent }}
                  >
                    <Icon className="w-5 h-5" />
                  </div>
                  {tool.badge && (
                    <span className="min-w-[22px] h-[22px] px-1.5 rounded-full bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-[11px] font-bold flex items-center justify-center tabular-nums">
                      {tool.badge}
                    </span>
                  )}
                </div>
                <div className="min-w-0">
                  <div className="text-sm font-extrabold tracking-tight truncate">{tool.title}</div>
                  <p className="mt-0.5 text-[11px] app-muted line-clamp-2 leading-snug">
                    {tool.desc}
                  </p>
                </div>
              </button>
            );
          })}
        </div>
      </section>
    </div>
  );
};
