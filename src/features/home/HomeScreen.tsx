import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  ArrowLeftRight,
  Briefcase,
  Calculator,
  FileStack,
  FileText,
  FolderArchive,
  Image as ImageIcon,
  Languages,
  LayoutGrid,
  Lock,
  Menu,
  Mic,
  Minimize2,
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
import { TextTranslatorPanel } from '../tools/TextTranslatorPanel';
import { CalculatorPanel } from '../tools/CalculatorPanel';
import { PdfToolsPanel } from '../tools/PdfToolsPanel';
import { ImageResizerPanel } from '../tools/ImageResizerPanel';
import { LockerPanel } from '../tools/LockerPanel';
import { VoiceRecorderPanel } from '../tools/VoiceRecorderPanel';
import { ZipToolPanel } from '../tools/ZipToolPanel';

type HomeToolSubView =
  | null
  | 'myapps'
  | 'texttranslate'
  | 'translator'
  | 'docs'
  | 'picture'
  | 'proenglish'
  | 'calculator'
  | 'pdf'
  | 'imageresizer'
  | 'locker'
  | 'recorder'
  | 'zip';

const VALID_SUB_VIEWS = [
  'myapps',
  'texttranslate',
  'translator',
  'docs',
  'picture',
  'proenglish',
  'calculator',
  'pdf',
  'imageresizer',
  'locker',
  'recorder',
  'zip',
];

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
      if (saved && VALID_SUB_VIEWS.includes(saved)) {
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

  if (subView === 'calculator') {
    return (
      <CalculatorPanel
        onClose={() => setSubView(null)}
        isBangla={isBangla}
        onShowToast={onShowToast}
      />
    );
  }

  if (subView !== null) {
    const subTitle =
      subView === 'myapps'
        ? strings.myAppsTitle
        : subView === 'texttranslate'
          ? isBangla
            ? 'টেক্সট ট্রান্সলেটর'
            : 'Text Translator'
          : subView === 'translator'
            ? strings.aiLiveTranslateTitle
            : subView === 'docs'
              ? strings.aiAnalyzeDocsTitle
              : subView === 'picture'
                ? isBangla
                  ? 'পিকচার ট্রান্সলেটর'
                  : 'Picture Translator'
                : subView === 'pdf'
                  ? isBangla
                    ? 'PDF টুলস'
                    : 'PDF Tools'
                  : subView === 'imageresizer'
                    ? isBangla
                      ? 'ইমেজ রিসাইজার'
                      : 'Image Resizer'
                    : subView === 'locker'
                      ? isBangla
                        ? 'প্রাইভেট লকার'
                        : 'Private Locker'
                      : subView === 'recorder'
                        ? isBangla
                          ? 'ভয়েস রেকর্ডার'
                          : 'Voice Recorder'
                        : subView === 'zip'
                          ? isBangla
                            ? 'জিপ ও আনজিপ'
                            : 'ZIP & Unzip'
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

        {subView === 'texttranslate' && (
          <TextTranslatorPanel isBangla={isBangla} onShowToast={onShowToast} />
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

        {subView === 'pdf' && (
          <PdfToolsPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {subView === 'imageresizer' && (
          <ImageResizerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {subView === 'locker' && (
          <LockerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {subView === 'recorder' && (
          <VoiceRecorderPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {subView === 'zip' && (
          <ZipToolPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
      </div>
    );
  }

  const tools = [
    {
      id: 'calculator' as const,
      title: isBangla ? 'ক্যালকুলেটর' : 'Calculator',
      desc: isBangla
        ? 'সায়েন্টিফিক, হিস্ট্রি, কারেন্সি ও ইউনিট'
        : 'Scientific, history, currency & units',
      icon: Calculator,
      gradStart: '#FFB347',
      gradEnd: '#FF6B00',
      glow: 'rgba(255, 149, 0, 0.45)',
      onClick: () => setSubView('calculator'),
    },
    {
      id: 'texttranslate' as const,
      title: isBangla ? 'টেক্সট ট্রান্সলেটর' : 'Text Translator',
      desc: isBangla
        ? 'লিখে বা পেস্ট করে দ্রুত অনুবাদ'
        : 'Instant text-to-text translate',
      icon: ArrowLeftRight,
      gradStart: '#22D3EE',
      gradEnd: '#2563EB',
      glow: 'rgba(37, 99, 235, 0.42)',
      onClick: () => setSubView('texttranslate'),
    },
    {
      id: 'translator' as const,
      title: strings.aiLiveTranslateTitle,
      desc: strings.toolLiveTranslatorDesc,
      icon: Languages,
      gradStart: '#2DD4BF',
      gradEnd: '#0E7490',
      glow: 'rgba(14, 116, 144, 0.42)',
      onClick: () => setSubView('translator'),
    },
    {
      id: 'picture' as const,
      title: isBangla ? 'পিকচার ট্রান্সলেটর' : 'Picture Translator',
      desc: isBangla ? 'ছবির লেখা পড়ে অনুবাদ' : 'Translate text from photos',
      icon: ImageIcon,
      gradStart: '#38BDF8',
      gradEnd: '#4F46E5',
      glow: 'rgba(56, 189, 248, 0.42)',
      onClick: () => setSubView('picture'),
    },
    {
      id: 'locker' as const,
      title: isBangla ? 'প্রাইভেট লকার' : 'Private Locker',
      desc: isBangla
        ? 'পাসওয়ার্ডসহ ছবি, ভিডিও, অডিও ও ফাইল'
        : 'Password vault with categories',
      icon: Lock,
      gradStart: '#F59E0B',
      gradEnd: '#B91C1C',
      glow: 'rgba(185, 28, 28, 0.44)',
      onClick: () => setSubView('locker'),
    },
    {
      id: 'recorder' as const,
      title: isBangla ? 'ভয়েস রেকর্ডার' : 'Voice Recorder',
      desc: isBangla
        ? 'ক্লিয়ার অডিও রেকর্ড ও প্লেব্যাক'
        : 'Record, pause & play audio clips',
      icon: Mic,
      gradStart: '#FB7185',
      gradEnd: '#E11D48',
      glow: 'rgba(225, 29, 72, 0.44)',
      onClick: () => setSubView('recorder'),
    },
    {
      id: 'zip' as const,
      title: isBangla ? 'জিপ / আনজিপ' : 'ZIP & Unzip',
      desc: isBangla
        ? 'পাসওয়ার্ডযুক্ত ZIP আনজিপ ও তৈরি'
        : 'Unzip password archives & pack',
      icon: FolderArchive,
      gradStart: '#A78BFA',
      gradEnd: '#4F46E5',
      glow: 'rgba(79, 70, 229, 0.44)',
      onClick: () => setSubView('zip'),
    },
    {
      id: 'pdf' as const,
      title: isBangla ? 'PDF টুলস' : 'PDF Tools',
      desc: isBangla ? 'ছবি → PDF, মার্জ ও কমপ্রেস' : 'Image to PDF, merge & compress',
      icon: FileStack,
      gradStart: '#FB7185',
      gradEnd: '#DC2626',
      glow: 'rgba(220, 38, 38, 0.42)',
      onClick: () => setSubView('pdf'),
    },
    {
      id: 'imageresizer' as const,
      title: isBangla ? 'ইমেজ রিসাইজার' : 'Image Resizer',
      desc: isBangla ? 'সাইজ ও কোয়ালিটি কমপ্রেস' : 'Resize & compress photos',
      icon: Minimize2,
      gradStart: '#F472B6',
      gradEnd: '#9333EA',
      glow: 'rgba(147, 51, 234, 0.42)',
      onClick: () => setSubView('imageresizer'),
    },
    {
      id: 'proenglish' as const,
      title: isBangla ? 'প্রফেশনাল ইংলিশ' : 'Professional English',
      desc: isBangla ? 'বাংলা থেকে ক্লায়েন্ট-রেডি ইংরেজি' : 'Client-ready English messages',
      icon: Briefcase,
      gradStart: '#34D399',
      gradEnd: '#059669',
      glow: 'rgba(5, 150, 105, 0.42)',
      onClick: () => setSubView('proenglish'),
    },
    {
      id: 'docs' as const,
      title: strings.aiAnalyzeDocsTitle,
      desc: strings.aiAnalyzeDocsDesc,
      icon: FileText,
      gradStart: '#818CF8',
      gradEnd: '#4338CA',
      glow: 'rgba(79, 70, 229, 0.42)',
      onClick: () => setSubView('docs'),
    },
    {
      id: 'myapps' as const,
      title: strings.myAppsTitle,
      desc: strings.toolMyAppsDesc,
      icon: LayoutGrid,
      gradStart: '#5EEAD4',
      gradEnd: '#0F766E',
      glow: 'rgba(20, 125, 131, 0.44)',
      badge: webApps.length > 0 ? String(webApps.length) : undefined,
      onClick: () => setSubView('myapps'),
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

      {/* Compact Tools Hub with glossy multi-stop gradient squircle icons */}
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
                className="group text-left rounded-3xl app-card border p-4 soft-3d-card flex flex-col justify-between gap-3 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
              >
                <div className="flex items-center justify-between gap-2 w-full">
                  <div
                    className="relative w-12 h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
                    style={{
                      background: `linear-gradient(145deg, ${tool.gradStart} 0%, ${tool.gradEnd} 100%)`,
                      boxShadow: `0 10px 22px -6px ${tool.glow}, inset 0 1px 1px rgba(255,255,255,0.55)`,
                    }}
                  >
                    {/* Top specular glass sheen */}
                    <span
                      aria-hidden="true"
                      className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
                    />
                    <Icon className="relative w-[23px] h-[23px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]" strokeWidth={2.2} />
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
