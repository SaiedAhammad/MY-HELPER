import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowLeftRight,
  BookOpen,
  Briefcase,
  Calculator,
  Camera,
  FileSearch,
  FileStack,
  FileText,
  FolderArchive,
  Gauge,
  Image as ImageIcon,
  Keyboard,
  KeyRound,
  Languages,
  LayoutGrid,
  Lock,
  Menu,
  Mic,
  Minimize2,
  Music,
  QrCode,
  ScanText,
  Scissors,
  Settings,
  ShieldCheck,
  Smartphone,
  Sparkles,
  Wallet,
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
import { KeyboardPreviewPanel } from '../tools/KeyboardPreviewPanel';
import { DictionaryPanel } from '../tools/DictionaryPanel';
import { PdfToolsPanel } from '../tools/PdfToolsPanel';
import { ImageResizerPanel } from '../tools/ImageResizerPanel';
import { LockerPanel } from '../tools/LockerPanel';
import { VoiceRecorderPanel } from '../tools/VoiceRecorderPanel';
import { ZipToolPanel } from '../tools/ZipToolPanel';
import { DocumentScannerPanel } from '../tools/DocumentScannerPanel';
import { QrBarcodePanel } from '../tools/QrBarcodePanel';
import { PdfSplitExtractPanel } from '../tools/PdfSplitExtractPanel';
import { OcrScannerPanel } from '../tools/OcrScannerPanel';
import { PasswordManagerPanel } from '../tools/PasswordManagerPanel';
import { AppLockPanel } from '../tools/AppLockPanel';
import { VideoToAudioPanel } from '../tools/VideoToAudioPanel';
import { MediaTrimmerPanel } from '../tools/MediaTrimmerPanel';
import { PassportPhotoPanel } from '../tools/PassportPhotoPanel';
import { ExpenseTrackerPanel } from '../tools/ExpenseTrackerPanel';
import { SpeedTestPanel } from '../tools/SpeedTestPanel';

type HubId =
  | 'translator'
  | 'pdf_docs'
  | 'media'
  | 'security'
  | 'finance'
  | 'utilities';

type ToolId =
  | 'texttranslate'
  | 'translator'
  | 'picture'
  | 'proenglish'
  | 'pdf'
  | 'pdfsplit'
  | 'docscanner'
  | 'ocrscanner'
  | 'docs'
  | 'zip'
  | 'imageresizer'
  | 'passport'
  | 'recorder'
  | 'video2audio'
  | 'trimmer'
  | 'locker'
  | 'passwords'
  | 'applock'
  | 'calculator'
  | 'expense'
  | 'qr'
  | 'speedtest'
  | 'myapps';

interface ToolTabDef {
  id: ToolId;
  labelEn: string;
  labelBn: string;
  icon: React.ComponentType<{ className?: string; strokeWidth?: number }>;
}

interface HubDef {
  id: HubId;
  titleEn: string;
  titleBn: string;
  descEn: string;
  descBn: string;
  icon: React.ComponentType<{ className?: string; strokeWidth?: number }>;
  gradStart: string;
  gradEnd: string;
  glow: string;
  tabs: ToolTabDef[];
}

const HUBS: HubDef[] = [
  {
    id: 'translator',
    titleEn: 'Translator Suite',
    titleBn: 'ট্রান্সলেটর',
    descEn: 'Text, live voice, picture OCR & Pro English',
    descBn: 'টেক্সট, ভয়েস, ছবির লেখা ও প্রো ইংলিশ',
    icon: Languages,
    gradStart: '#22D3EE',
    gradEnd: '#2563EB',
    glow: 'rgba(37, 99, 235, 0.44)',
    tabs: [
      { id: 'texttranslate', labelEn: 'Text Translate', labelBn: 'টেক্সট', icon: ArrowLeftRight },
      { id: 'translator', labelEn: 'Live Voice', labelBn: 'লাইভ ভয়েস', icon: Languages },
      { id: 'picture', labelEn: 'Picture OCR', labelBn: 'ছবি অনুবাদ', icon: ImageIcon },
      { id: 'proenglish', labelEn: 'Pro English', labelBn: 'প্রো ইংলিশ', icon: Briefcase },
    ],
  },
  {
    id: 'pdf_docs',
    titleEn: 'PDF & Docs',
    titleBn: 'PDF ও ডকুমেন্টস',
    descEn: 'PDF maker, split, scanner, OCR, docs & ZIP',
    descBn: 'PDF, স্প্লিট, স্ক্যানার, OCR, ডক্স ও ZIP',
    icon: FileStack,
    gradStart: '#FB7185',
    gradEnd: '#DC2626',
    glow: 'rgba(220, 38, 38, 0.44)',
    tabs: [
      { id: 'pdf', labelEn: 'PDF Tools', labelBn: 'PDF টুলস', icon: FileStack },
      { id: 'pdfsplit', labelEn: 'Split & Extract', labelBn: 'স্প্লিট / ছবি', icon: FileSearch },
      { id: 'docscanner', labelEn: 'Doc Scanner', labelBn: 'ডক স্ক্যানার', icon: Camera },
      { id: 'ocrscanner', labelEn: 'OCR Text', labelBn: 'OCR কপি', icon: ScanText },
      { id: 'docs', labelEn: 'Analyze Docs', labelBn: 'এনালাইজ ডক্স', icon: FileText },
      { id: 'zip', labelEn: 'ZIP / Unzip', labelBn: 'জিপ / আনজিপ', icon: FolderArchive },
    ],
  },
  {
    id: 'media',
    titleEn: 'Photo & Media',
    titleBn: 'ছবি ও মিডিয়া',
    descEn: 'Resize, passport photo, recorder, MP3 & trim',
    descBn: 'রিসাইজ, পাসপোর্ট ফটো, রেকর্ডার, MP3 ও ট্রিম',
    icon: Sparkles,
    gradStart: '#F472B6',
    gradEnd: '#9333EA',
    glow: 'rgba(147, 51, 234, 0.44)',
    tabs: [
      { id: 'imageresizer', labelEn: 'Image Resizer', labelBn: 'রিসাইজার', icon: Minimize2 },
      { id: 'passport', labelEn: 'Passport & BG', labelBn: 'পাসপোর্ট ফটো', icon: Camera },
      { id: 'recorder', labelEn: 'Voice Recorder', labelBn: 'ভয়েস রেকর্ডার', icon: Mic },
      { id: 'video2audio', labelEn: 'Video → MP3', labelBn: 'ভিডিও → অডিও', icon: Music },
      { id: 'trimmer', labelEn: 'Audio/Video Trim', labelBn: 'ট্রিমার', icon: Scissors },
    ],
  },
  {
    id: 'security',
    titleEn: 'Security & Vault',
    titleBn: 'নিরাপত্তা ও লকার',
    descEn: 'Private locker, password vault & app lock',
    descBn: 'লকার, পাসওয়ার্ড ম্যানেজার ও অ্যাপ লক',
    icon: ShieldCheck,
    gradStart: '#F59E0B',
    gradEnd: '#B91C1C',
    glow: 'rgba(185, 28, 28, 0.44)',
    tabs: [
      { id: 'locker', labelEn: 'Private Locker', labelBn: 'প্রাইভেট লকার', icon: Lock },
      { id: 'passwords', labelEn: 'Passwords', labelBn: 'পাসওয়ার্ড', icon: KeyRound },
      { id: 'applock', labelEn: 'App Lock', labelBn: 'অ্যাপ লক', icon: Smartphone },
    ],
  },
  {
    id: 'finance',
    titleEn: 'Budget Tracker',
    titleBn: 'বাজেট ট্র্যাকার',
    descEn: 'Income, expense & monthly budget planner',
    descBn: 'দৈনিক আয়-ব্যয় ও মাসিক বাজেট ট্র্যাকার',
    icon: Wallet,
    gradStart: '#FFB347',
    gradEnd: '#EA580C',
    glow: 'rgba(234, 88, 12, 0.44)',
    tabs: [
      { id: 'expense', labelEn: 'Budget Tracker', labelBn: 'আয়-ব্যয়', icon: Wallet },
    ],
  },
  {
    id: 'utilities',
    titleEn: 'Smart Utilities',
    titleBn: 'স্মার্ট টুলস',
    descEn: 'QR/barcode scanner & internet speed test',
    descBn: 'QR/বারকোড স্ক্যানার ও স্পিড টেস্ট',
    icon: QrCode,
    gradStart: '#5EEAD4',
    gradEnd: '#0F766E',
    glow: 'rgba(15, 118, 110, 0.44)',
    tabs: [
      { id: 'qr', labelEn: 'QR & Barcode', labelBn: 'QR / বারকোড', icon: QrCode },
      { id: 'speedtest', labelEn: 'Speed Test', labelBn: 'স্পিড টেস্ট', icon: Gauge },
    ],
  },
];

const VALID_HUB_IDS = HUBS.map((h) => h.id);

function findHubForTool(tool: ToolId): HubDef | undefined {
  return HUBS.find((h) => h.tabs.some((t) => t.id === tool));
}

interface HomeScreenProps {
  strings: StringResources;
  webApps: WebAppItem[];
  activeDownloadsCount: number;
  onAddApp: (name: string, url: string, color: string, iconUrl?: string) => void;
  onUpdateApp: (id: string, name: string, url: string, color: string, iconUrl?: string) => void;
  onDeleteApp: (id: string) => void;
  onLaunchApp: (app: WebAppItem) => void;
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
  onOpenMenu,
  onOpenSettings,
  onShowToast,
}) => {
  const isBangla = strings.navHome === 'হোম';

  const [activeHubId, setActiveHubId] = useState<HubId | null>(() => {
    try {
      const saved = sessionStorage.getItem('myhelper_home_hub');
      if (saved && VALID_HUB_IDS.includes(saved as HubId)) {
        return saved as HubId;
      }
    } catch {
      // ignore
    }
    return null;
  });

  const [activeToolId, setActiveToolId] = useState<ToolId | null>(() => {
    try {
      const saved = sessionStorage.getItem('myhelper_home_tool') as ToolId | null;
      if (saved && findHubForTool(saved)) {
        return saved;
      }
    } catch {
      // ignore
    }
    return null;
  });

  const [showCalcOverlay, setShowCalcOverlay] = useState(false);
  const [showKeyboardOverlay, setShowKeyboardOverlay] = useState(false);
  const [showDictionaryOverlay, setShowDictionaryOverlay] = useState(false);
  const [showMyApps, setShowMyApps] = useState(() => {
    try {
      return sessionStorage.getItem('myhelper_home_myapps') === '1';
    } catch {
      return false;
    }
  });

  const scrollPositionsRef = useRef<Record<string, number>>({});

  const saveScroll = useCallback((key: string) => {
    scrollPositionsRef.current[key] = window.scrollY;
  }, []);

  const restoreScroll = useCallback((key: string) => {
    const y = scrollPositionsRef.current[key] ?? 0;
    requestAnimationFrame(() => {
      window.scrollTo({ top: y, behavior: 'instant' as ScrollBehavior });
    });
  }, []);

  const openCalcOverlay = useCallback(() => {
    const key = showMyApps
      ? 'myapps'
      : activeHubId
      ? (activeToolId ? `tool:${activeToolId}` : `hub:${activeHubId}`)
      : 'home';
    saveScroll(key);
    setShowCalcOverlay(true);
    try {
      window.history.pushState({ myhelperCalc: true }, '');
    } catch {
      // ignore
    }
  }, [activeHubId, activeToolId, saveScroll, showMyApps]);

  const closeCalcOverlay = useCallback(() => {
    setShowCalcOverlay(false);
    const key = showMyApps
      ? 'myapps'
      : activeHubId
      ? (activeToolId ? `tool:${activeToolId}` : `hub:${activeHubId}`)
      : 'home';
    restoreScroll(key);
  }, [activeHubId, activeToolId, restoreScroll, showMyApps]);

  const openKeyboardOverlay = useCallback(() => {
    saveScroll('home');
    setShowKeyboardOverlay(true);
    try {
      window.history.pushState({ myhelperKbd: true }, '');
    } catch {
      // ignore
    }
  }, [saveScroll]);

  const closeKeyboardOverlay = useCallback(() => {
    setShowKeyboardOverlay(false);
    restoreScroll('home');
  }, [restoreScroll]);

  const openDictionaryOverlay = useCallback(() => {
    saveScroll('home');
    setShowDictionaryOverlay(true);
    try {
      window.history.pushState({ myhelperDict: true }, '');
    } catch {
      // ignore
    }
  }, [saveScroll]);

  const closeDictionaryOverlay = useCallback(() => {
    setShowDictionaryOverlay(false);
    restoreScroll('home');
  }, [restoreScroll]);

  const openMyApps = useCallback(() => {
    saveScroll('home');
    setActiveHubId(null);
    setActiveToolId(null);
    setShowMyApps(true);
    restoreScroll('myapps');
    try {
      window.history.pushState({ myhelperMyApps: true }, '');
    } catch {
      // ignore
    }
  }, [restoreScroll, saveScroll]);

  const closeMyApps = useCallback(() => {
    setShowMyApps(false);
    restoreScroll('home');
  }, [restoreScroll]);

  const openHub = useCallback((hubId: HubId, preferredTool?: ToolId) => {
    const hub = HUBS.find((h) => h.id === hubId);
    if (!hub) return;
    saveScroll('home');
    const nextTool = preferredTool && hub.tabs.some((t) => t.id === preferredTool)
      ? preferredTool
      : null;
    setShowMyApps(false);
    setActiveHubId(hubId);
    setActiveToolId(nextTool);
    restoreScroll(nextTool ? `tool:${nextTool}` : `hub:${hubId}`);
    try {
      window.history.pushState({ myhelperHub: hubId, tool: nextTool }, '');
    } catch {
      // ignore
    }
  }, [restoreScroll, saveScroll]);

  const closeHub = useCallback(() => {
    setShowCalcOverlay(false);
    setActiveHubId(null);
    setActiveToolId(null);
    restoreScroll('home');
  }, [restoreScroll]);

  const handleHubBack = useCallback(() => {
    if (activeToolId !== null) {
      const prevHub = activeHubId;
      setActiveToolId(null);
      if (prevHub) restoreScroll(`hub:${prevHub}`);
    } else {
      closeHub();
    }
  }, [activeHubId, activeToolId, closeHub, restoreScroll]);

  // Persist active hub & tab for soft reloads
  useEffect(() => {
    try {
      if (showMyApps) {
        sessionStorage.setItem('myhelper_home_myapps', '1');
      } else {
        sessionStorage.removeItem('myhelper_home_myapps');
      }
      if (activeHubId) {
        sessionStorage.setItem('myhelper_home_hub', activeHubId);
      } else {
        sessionStorage.removeItem('myhelper_home_hub');
      }
      if (activeToolId) {
        sessionStorage.setItem('myhelper_home_tool', activeToolId);
      } else {
        sessionStorage.removeItem('myhelper_home_tool');
      }
    } catch {
      // ignore
    }
  }, [activeHubId, activeToolId, showMyApps]);

  // Browser / Android hardware Back button pops overlays, My Apps, or active Hub instead of exiting
  useEffect(() => {
    const onPopState = () => {
      if (showKeyboardOverlay) {
        closeKeyboardOverlay();
        return;
      }
      if (showDictionaryOverlay) {
        closeDictionaryOverlay();
        return;
      }
      if (showCalcOverlay) {
        closeCalcOverlay();
        return;
      }
      if (showMyApps) {
        closeMyApps();
        return;
      }
      if (activeHubId !== null) {
        handleHubBack();
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [activeHubId, closeCalcOverlay, closeDictionaryOverlay, closeKeyboardOverlay, closeMyApps, handleHubBack, showCalcOverlay, showDictionaryOverlay, showKeyboardOverlay, showMyApps]);

  const activeHub = activeHubId ? HUBS.find((h) => h.id === activeHubId) ?? null : null;

  if (showKeyboardOverlay) {
    return (
      <KeyboardPreviewPanel
        onClose={closeKeyboardOverlay}
        isBangla={isBangla}
        onShowToast={onShowToast}
      />
    );
  }

  if (showDictionaryOverlay) {
    return (
      <DictionaryPanel
        onClose={closeDictionaryOverlay}
        isBangla={isBangla}
        onShowToast={onShowToast}
      />
    );
  }

  if (showCalcOverlay) {
    return (
      <CalculatorPanel
        onClose={closeCalcOverlay}
        isBangla={isBangla}
        onShowToast={onShowToast}
      />
    );
  }

  if (showMyApps) {
    return (
      <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
        <header className="flex items-center justify-between gap-3 mb-5">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={closeMyApps}
              aria-label={strings.navHome}
              className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div className="min-w-0">
              <h1 className="text-xl sm:text-2xl font-extrabold tracking-tight truncate">
                {strings.myAppsTitle}
              </h1>
              <p className="text-[11px] app-muted truncate">
                {strings.toolMyAppsDesc}
              </p>
            </div>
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

        <MyAppsSection
          strings={strings}
          apps={webApps}
          onAddApp={onAddApp}
          onUpdateApp={onUpdateApp}
          onDeleteApp={onDeleteApp}
          onLaunchApp={onLaunchApp}
        />
      </div>
    );
  }

  if (activeHub) {
    const selectedTabDef = activeToolId
      ? activeHub.tabs.find((t) => t.id === activeToolId) ?? null
      : null;
    const currentTool: ToolId | null = selectedTabDef ? selectedTabDef.id : null;

    return (
      <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter">
        <header className="flex items-center justify-between gap-3 mb-5">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={handleHubBack}
              aria-label={strings.navHome}
              className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div className="min-w-0">
              <h1 className="text-xl sm:text-2xl font-extrabold tracking-tight truncate">
                {selectedTabDef
                  ? (isBangla ? selectedTabDef.labelBn : selectedTabDef.labelEn)
                  : (isBangla ? activeHub.titleBn : activeHub.titleEn)}
              </h1>
              <p className="text-[11px] app-muted truncate">
                {selectedTabDef
                  ? (isBangla ? activeHub.titleBn : activeHub.titleEn)
                  : (isBangla ? activeHub.descBn : activeHub.descEn)}
              </p>
            </div>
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

        {/* Compact 2-column app-icon grid sub-page when no tool is open */}
        {!currentTool && (
          <div className="grid grid-cols-2 gap-3">
            {activeHub.tabs.map((tab) => {
              const TabIcon = tab.icon;
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => {
                    if (tab.id === 'calculator') {
                      openCalcOverlay();
                      return;
                    }
                    saveScroll(`hub:${activeHub.id}`);
                    setActiveToolId(tab.id);
                    requestAnimationFrame(() => window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior }));
                    try {
                      window.history.pushState({ myhelperHub: activeHub.id, tool: tab.id }, '');
                    } catch {
                      // ignore
                    }
                  }}
                  className="group text-left rounded-2xl app-card border p-3 soft-3d-card flex items-center gap-3 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
                >
                  <div
                    className="relative w-10 h-10 rounded-[13px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
                    style={{
                      background: `linear-gradient(145deg, ${activeHub.gradStart} 0%, ${activeHub.gradEnd} 100%)`,
                      boxShadow: `0 6px 14px -4px ${activeHub.glow}, inset 0 1px 1px rgba(255,255,255,0.5)`,
                    }}
                  >
                    <TabIcon className="relative w-[19px] h-[19px]" strokeWidth={2.2} />
                  </div>
                  <span className="text-[13px] font-bold tracking-tight leading-snug line-clamp-2 flex-1">
                    {isBangla ? tab.labelBn : tab.labelEn}
                  </span>
                </button>
              );
            })}
          </div>
        )}

        {/* Render selected tool panel */}
        {currentTool === 'texttranslate' && (
          <TextTranslatorPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'translator' && (
          <div className="space-y-6">
            <LiveTranslatePanel strings={strings} onShowToast={onShowToast} />
            <TranscribeAudioPanel strings={strings} onShowToast={onShowToast} />
          </div>
        )}
        {currentTool === 'picture' && (
          <PictureTranslatorPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'proenglish' && (
          <ProEnglishPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {currentTool === 'pdf' && (
          <PdfToolsPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'pdfsplit' && (
          <PdfSplitExtractPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'docscanner' && (
          <DocumentScannerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'ocrscanner' && (
          <OcrScannerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'docs' && (
          <AnalyzeDocsPanel strings={strings} onShowToast={onShowToast} />
        )}
        {currentTool === 'zip' && (
          <ZipToolPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {currentTool === 'imageresizer' && (
          <ImageResizerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'passport' && (
          <PassportPhotoPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'recorder' && (
          <VoiceRecorderPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'video2audio' && (
          <VideoToAudioPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'trimmer' && (
          <MediaTrimmerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {currentTool === 'locker' && (
          <LockerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'passwords' && (
          <PasswordManagerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'applock' && (
          <AppLockPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}

        {currentTool === 'expense' && (
          <ExpenseTrackerPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'calculator' && (
          <div className="rounded-3xl app-card border p-6 text-center space-y-3">
            <Calculator className="w-10 h-10 mx-auto app-accent-text" />
            <div className="font-extrabold text-base">
              {isBangla ? 'সায়েন্টিফিক ক্যালকুলেটর' : 'Scientific Calculator'}
            </div>
            <button
              type="button"
              onClick={openCalcOverlay}
              className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold cursor-pointer helper-press"
            >
              {isBangla ? 'ক্যালকুলেটর খুলুন' : 'Open Calculator'}
            </button>
          </div>
        )}

        {currentTool === 'qr' && (
          <QrBarcodePanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'speedtest' && (
          <SpeedTestPanel isBangla={isBangla} onShowToast={onShowToast} />
        )}
        {currentTool === 'myapps' && (
          <MyAppsSection
            strings={strings}
            apps={webApps}
            onAddApp={onAddApp}
            onUpdateApp={onUpdateApp}
            onDeleteApp={onDeleteApp}
            onLaunchApp={onLaunchApp}
          />
        )}
      </div>
    );
  }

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

      {/* Top Quick Access Cards: My Apps & Calculator (50/50 split) */}
      <section className="mt-7 grid grid-cols-2 gap-3">
        {/* My Apps Card */}
        <button
          type="button"
          onClick={openMyApps}
          className="group text-left rounded-3xl app-card border p-3.5 sm:p-4 soft-3d-card flex items-center gap-3 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
        >
          <div
            className="relative w-11 h-11 sm:w-12 sm:h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
            style={{
              background: 'linear-gradient(145deg, #2DD4BF 0%, #0F766E 100%)',
              boxShadow: '0 8px 18px -4px rgba(15, 118, 110, 0.44), inset 0 1px 1px rgba(255,255,255,0.55)',
            }}
          >
            <span
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
            />
            <LayoutGrid
              className="relative w-[22px] h-[22px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]"
              strokeWidth={2.2}
            />
          </div>
          <div className="min-w-0 flex-1">
            <div className="flex items-center gap-1.5">
              <span className="text-sm sm:text-[15px] font-extrabold tracking-tight truncate">
                {strings.myAppsTitle}
              </span>
              {webApps.length > 0 && (
                <span className="min-w-[18px] h-[18px] px-1 rounded-full bg-[#147D83]/15 dark:bg-[#7FF0E8]/15 text-[#147D83] dark:text-[#7FF0E8] text-[10px] font-extrabold flex items-center justify-center tabular-nums">
                  {webApps.length}
                </span>
              )}
            </div>
            <p className="mt-0.5 text-[11px] app-muted truncate">
              {isBangla ? 'পছন্দের শর্টকাট' : 'Web & Apps'}
            </p>
          </div>
        </button>

        {/* Quick Calculator Card */}
        <button
          type="button"
          onClick={openCalcOverlay}
          className="group text-left rounded-3xl app-card border p-3.5 sm:p-4 soft-3d-card flex items-center gap-3 cursor-pointer helper-press hover:border-[#EA580C]/60 dark:hover:border-[#FFB347]/60"
        >
          <div
            className="relative w-11 h-11 sm:w-12 sm:h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
            style={{
              background: 'linear-gradient(145deg, #FFB347 0%, #EA580C 100%)',
              boxShadow: '0 8px 18px -4px rgba(234, 88, 12, 0.44), inset 0 1px 1px rgba(255,255,255,0.55)',
            }}
          >
            <span
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
            />
            <Calculator
              className="relative w-[22px] h-[22px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]"
              strokeWidth={2.2}
            />
          </div>
          <div className="min-w-0 flex-1">
            <span className="text-sm sm:text-[15px] font-extrabold tracking-tight truncate block">
              {isBangla ? 'ক্যালকুলেটর' : 'Calculator'}
            </span>
            <p className="mt-0.5 text-[11px] app-muted truncate">
              {isBangla ? 'দ্রুত হিসাব করুন' : 'Quick Calc'}
            </p>
          </div>
        </button>

        {/* My Keyboard Card */}
        <button
          type="button"
          onClick={openKeyboardOverlay}
          className="group text-left rounded-3xl app-card border p-3.5 sm:p-4 soft-3d-card flex items-center gap-3 cursor-pointer helper-press hover:border-[#6366F1]/60 dark:hover:border-[#818CF8]/60"
        >
          <div
            className="relative w-11 h-11 sm:w-12 sm:h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
            style={{
              background: 'linear-gradient(145deg, #818CF8 0%, #4F46E5 100%)',
              boxShadow: '0 8px 18px -4px rgba(79, 70, 229, 0.44), inset 0 1px 1px rgba(255,255,255,0.55)',
            }}
          >
            <span
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
            />
            <Keyboard
              className="relative w-[22px] h-[22px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]"
              strokeWidth={2.2}
            />
          </div>
          <div className="min-w-0 flex-1">
            <span className="text-sm sm:text-[15px] font-extrabold tracking-tight truncate block">
              {isBangla ? 'মাই কিবোর্ড' : 'My Keyboard'}
            </span>
            <p className="mt-0.5 text-[11px] app-muted truncate">
              {isBangla ? 'বাংলা · ইংরেজি · আরবি' : 'BN · EN · AR'}
            </p>
          </div>
        </button>

        {/* Dictionary Card */}
        <button
          type="button"
          onClick={openDictionaryOverlay}
          className="group text-left rounded-3xl app-card border p-3.5 sm:p-4 soft-3d-card flex items-center gap-3 cursor-pointer helper-press hover:border-[#0284C7]/60 dark:hover:border-[#38BDF8]/60"
        >
          <div
            className="relative w-11 h-11 sm:w-12 sm:h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
            style={{
              background: 'linear-gradient(145deg, #38BDF8 0%, #0369A1 100%)',
              boxShadow: '0 8px 18px -4px rgba(3, 105, 161, 0.44), inset 0 1px 1px rgba(255,255,255,0.55)',
            }}
          >
            <span
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
            />
            <BookOpen
              className="relative w-[22px] h-[22px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]"
              strokeWidth={2.2}
            />
          </div>
          <div className="min-w-0 flex-1">
            <span className="text-sm sm:text-[15px] font-extrabold tracking-tight truncate block">
              {isBangla ? 'ডিকশনারি' : 'Dictionary'}
            </span>
            <p className="mt-0.5 text-[11px] app-muted truncate">
              {isBangla ? '৫,৯৩৭ শব্দ' : '5,937 Words'}
            </p>
          </div>
        </button>
      </section>

      {/* 6 Cohesive Grouped Tool Hubs */}
      <section className="mt-6">
        <div className="flex items-center justify-between px-0.5 mb-3">
          <h2 className="text-base sm:text-lg font-extrabold tracking-tight">
            {strings.allToolsHeading}
          </h2>
          <span className="text-[11px] font-bold app-muted">
            {isBangla ? '৬টি ক্যাটাগরি · ২২টি টুল' : '6 Hubs · 22 Tools'}
          </span>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-3 gap-3.5">
          {HUBS.map((hub) => {
            const Icon = hub.icon;
            return (
              <button
                key={hub.id}
                type="button"
                onClick={() => openHub(hub.id)}
                className="group text-left rounded-3xl app-card border p-4 soft-3d-card flex flex-col justify-between gap-3.5 cursor-pointer helper-press hover:border-[#147D83]/60 dark:hover:border-[#7FF0E8]/60"
              >
                <div className="flex items-center justify-between gap-2 w-full">
                  <div
                    className="relative w-12 h-12 rounded-[16px] flex items-center justify-center text-white shrink-0 overflow-hidden ring-1 ring-inset ring-white/35 transition-transform duration-200 group-hover:scale-105"
                    style={{
                      background: `linear-gradient(145deg, ${hub.gradStart} 0%, ${hub.gradEnd} 100%)`,
                      boxShadow: `0 10px 22px -6px ${hub.glow}, inset 0 1px 1px rgba(255,255,255,0.55)`,
                    }}
                  >
                    <span
                      aria-hidden="true"
                      className="pointer-events-none absolute inset-x-0 top-0 h-1/2 rounded-b-[40%] bg-gradient-to-b from-white/45 via-white/15 to-transparent"
                    />
                    <Icon
                      className="relative w-[24px] h-[24px] drop-shadow-[0_1px_2px_rgba(0,0,0,0.28)]"
                      strokeWidth={2.2}
                    />
                  </div>
                  <span className="min-w-[24px] h-[22px] px-2 rounded-full bg-[#147D83]/15 dark:bg-[#7FF0E8]/15 text-[#147D83] dark:text-[#7FF0E8] text-[11px] font-extrabold flex items-center justify-center tabular-nums">
                    {hub.tabs.length}
                  </span>
                </div>
                <div className="min-w-0">
                  <div className="text-sm sm:text-[15px] font-extrabold tracking-tight truncate">
                    {isBangla ? hub.titleBn : hub.titleEn}
                  </div>
                  <p className="mt-1 text-[11px] app-muted line-clamp-2 leading-snug">
                    {isBangla ? hub.descBn : hub.descEn}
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
