import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  Briefcase,
  FileText,
  Image as ImageIcon,
  Languages,
  LayoutGrid,
  Menu,
  RefreshCw,
  Settings,
} from 'lucide-react';
import { WebAppItem } from '../../types/app';
import { StringResources } from '../../i18n/strings';
import { RobotAvatar } from '../../components/RobotAvatar';
import { MyAppsSection } from '../myapps/MyAppsScreen';
import { LiveTranslatePanel } from '../aihub/LiveTranslatePanel';
import { TranscribeAudioPanel } from '../aihub/TranscribeAudioPanel';
import { AnalyzeDocsPanel } from '../aihub/AnalyzeDocsPanel';
import { PictureTranslatorPanel } from '../tools/PictureTranslatorPanel';
import { ProEnglishPanel } from '../tools/ProEnglishPanel';

type HomeToolSubView = null | 'myapps' | 'translator' | 'docs' | 'picture' | 'proenglish';

interface HomeScreenProps {
  strings: StringResources;
  webApps: WebAppItem[];
  activeDownloadsCount: number;
  onAddApp: (name: string, url: string, color: string, iconUrl?: string) => void;
  onUpdateApp: (id: string, name: string, url: string, color: string, iconUrl?: string) => void;
  onDeleteApp: (id: string) => void;
  onLaunchApp: (app: WebAppItem) => void;
  onCheckUpdates: () => void;
  onOpenMenu: () => void;
  onOpenSettings: () => void;
  onShowToast: (msg: string) => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  strings,
  webApps,
  activeDownloadsCount,
  onAddApp,
  onUpdateApp,
  onDeleteApp,
  onLaunchApp,
  onCheckUpdates,
  onOpenMenu,
  onOpenSettings,
  onShowToast,
}) => {
  const isBangla = strings.navHome === 'হোম';
  const [subView, setSubView] = useState<HomeToolSubView>(() => {
    try {
      const saved = sessionStorage.getItem('myhelper_home_tool');
      if (saved && ['myapps', 'translator', 'docs', 'picture', 'proenglish'].includes(saved)) {
        return saved as HomeToolSubView;
      }
    } catch {
      // ignore
    }
    return null;
  });

  useEffect(() => {
    try {
      if (subView) {
        sessionStorage.setItem('myhelper_home_tool', subView);
      } else {
        sessionStorage.removeItem('myhelper_home_tool');
      }
    } catch {
      // ignore
    }
  }, [subView]);

  if (subView !== null) {
    const subTitle =
      subView === 'myapps'
        ? strings.myAppsTitle
        : subView === 'translator'
          ? strings.aiLiveTranslateTitle
          : subView === 'docs'
            ? strings.aiAnalyzeDocsTitle
            : subView === 'picture'
              ? isBangla
                ? 'পিকচার ট্রান্সলেটর'
                : 'Picture Translator'
              : isBangla
                ? 'প্রফেশনাল ইংলিশ'
                : 'Professional English';

    return (
      <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
        <header className="flex items-center justify-between gap-3 mb-5">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setSubView(null)}
              aria-label={strings.navHome}
              className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <h1 className="text-2xl sm:text-[26px] font-extrabold tracking-tight truncate">
              {subTitle}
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

        {subView === 'myapps' && (
          <MyAppsSection
            strings={strings}
            apps={webApps}
            onAddApp={onAddApp}
            onUpdateApp={onUpdateApp}
            onDeleteApp={onDeleteApp}
            onLaunchApp={onLaunchApp}
          />
        )}

        {subView === 'translator' && (
          <div className="space-y-6">
            <LiveTranslatePanel strings={strings} onShowToast={onShowToast} />
            <TranscribeAudioPanel strings={strings} onShowToast={onShowToast} />
          </div>
        )}

        {subView === 'docs' && (
          <AnalyzeDocsPanel strings={strings} onShowToast={onShowToast} />
        )}

        {subView === 'picture' && (
          <PictureTranslatorPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {subView === 'proenglish' && (
          <ProEnglishPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
      </div>
    );
  }

  const tools = [
    {
      id: 'myapps' as const,
      title: strings.myAppsTitle,
      desc: strings.toolMyAppsDesc,
      icon: LayoutGrid,
      accent: '#147D83',
      badge: webApps.length > 0 ? String(webApps.length) : undefined,
      onClick: () => setSubView('myapps'),
    },
    {
      id: 'translator' as const,
      title: strings.aiLiveTranslateTitle,
      desc: strings.toolLiveTranslatorDesc,
      icon: Languages,
      accent: '#0E7490',
      onClick: () => setSubView('translator'),
    },
    {
      id: 'picture' as const,
      title: isBangla ? 'পিকচার ট্রান্সলেটর' : 'Picture Translator',
      desc: isBangla ? 'ছবির লেখা পড়ে অনুবাদ' : 'Translate text from photos',
      icon: ImageIcon,
      accent: '#0284C7',
      onClick: () => setSubView('picture'),
    },
    {
      id: 'proenglish' as const,
      title: isBangla ? 'প্রফেশনাল ইংলিশ' : 'Professional English',
      desc: isBangla ? 'বাংলা থেকে ক্লায়েন্ট-রেডি ইংরেজি' : 'Client-ready English messages',
      icon: Briefcase,
      accent: '#059669',
      onClick: () => setSubView('proenglish'),
    },
    {
      id: 'docs' as const,
      title: strings.aiAnalyzeDocsTitle,
      desc: strings.aiAnalyzeDocsDesc,
      icon: FileText,
      accent: '#4F46E5',
      onClick: () => setSubView('docs'),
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

      {/* Compact Tools Hub */}
      <section className="mt-7">
        <h2 className="text-base sm:text-lg font-extrabold tracking-tight px-0.5 mb-3">
          {strings.allToolsHeading}
        </h2>
        <div className="grid grid-cols-2 sm:grid-cols-3 gap-3.5">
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
                    className="w-11 h-11 rounded-2xl flex items-center justify-center text-white shrink-0 shadow-md"
                    style={{ backgroundColor: tool.accent }}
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

      {/* Lower subtle Check Updates strip */}
      <section className="mt-16 pt-2">
        <button
          type="button"
          onClick={onCheckUpdates}
          className="w-full rounded-2xl app-card border px-4 py-3 flex items-center justify-between gap-3 soft-3d-card cursor-pointer helper-press hover:border-[#147D83]/50 dark:hover:border-[#7FF0E8]/50"
        >
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-9 h-9 rounded-xl app-accent-soft flex items-center justify-center shrink-0">
              <RefreshCw className="w-4 h-4" />
            </div>
            <div className="text-left min-w-0">
              <div className="text-xs font-bold truncate">{strings.toolCheckUpdates}</div>
              <div className="text-[11px] app-muted truncate">{strings.toolCheckUpdatesDesc}</div>
            </div>
          </div>
          <span className="text-[11px] font-bold app-accent-text font-mono shrink-0">
            v{strings.versionValue}
          </span>
        </button>
      </section>
    </div>
  );
};
