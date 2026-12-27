import React, { useRef } from 'react';
import { ClipboardPaste, Menu, Settings, X } from 'lucide-react';
import {
  DownloadItem,
  DownloadQuality,
  QUALITY_OPTIONS,
  ROBOT_ICON_PATH,
} from '../../types/app';
import { getQualityLabel, StringResources } from '../../i18n/strings';
import { CircularDownloadButton } from '../../components/CircularDownloadButton';
import { formatBytes, formatSpeed } from '../../utils/format';

interface HomeScreenProps {
  strings: StringResources;
  urlInput: string;
  onUrlChange: (val: string) => void;
  selectedQuality: DownloadQuality;
  onQualityChange: (q: DownloadQuality) => void;
  inputError: string | null;
  sharedNotice: string | null;
  onPaste: () => void;
  onPrimaryAction: () => void;
  featuredDownload: DownloadItem | null;
  totalActiveSpeed: number;
  activeCount: number;
  queuedCount: number;
  onOpenMenu: () => void;
  onOpenSettings: () => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  strings,
  urlInput,
  onUrlChange,
  selectedQuality,
  onQualityChange,
  inputError,
  sharedNotice,
  onPaste,
  onPrimaryAction,
  featuredDownload,
  totalActiveSpeed,
  activeCount,
  queuedCount,
  onOpenMenu,
  onOpenSettings,
}) => {
  const inputRef = useRef<HTMLInputElement>(null);

  const orbMode: 'idle' | 'downloading' | 'paused' = featuredDownload
    ? featuredDownload.status === 'downloading'
      ? 'downloading'
      : featuredDownload.status === 'paused'
        ? 'paused'
        : 'idle'
    : 'idle';

  const orbProgress =
    featuredDownload && featuredDownload.totalBytes && featuredDownload.totalBytes > 0
      ? featuredDownload.receivedBytes / featuredDownload.totalBytes
      : featuredDownload && featuredDownload.status === 'downloading'
        ? 0.28
        : 0;

  const orbLabel =
    orbMode === 'downloading'
      ? strings.downloadingBtn
      : orbMode === 'paused'
        ? strings.pausedBtn
        : strings.downloadBtn;

  const orbSublabel =
    featuredDownload && (orbMode === 'downloading' || orbMode === 'paused')
      ? featuredDownload.totalBytes && featuredDownload.totalBytes > 0
        ? `${Math.round(orbProgress * 100)}%`
        : formatBytes(featuredDownload.receivedBytes)
      : selectedQuality !== 'best'
        ? getQualityLabel(strings, selectedQuality)
        : undefined;

  return (
    <div className="w-full max-w-2xl mx-auto px-4 sm:px-6 pt-5 pb-32 animate-page-enter">
      {/* Clean Header: Robot + Name on left, Tools/Settings + Hamburger Menu on right */}
      <header className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-11 h-11 rounded-2xl overflow-hidden shrink-0 ring-1 ring-[#16224A]/10 dark:ring-[#7FF0E8]/35 shadow-lg">
            <img
              src={ROBOT_ICON_PATH}
              alt={strings.appName}
              className="w-full h-full object-cover"
            />
          </div>
          <h1 className="text-2xl sm:text-[26px] font-extrabold tracking-tight truncate">
            {strings.appName}
          </h1>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label={strings.menuTools}
            className="min-h-[42px] px-3 rounded-2xl app-card border flex items-center gap-1.5 text-xs font-semibold soft-3d-card cursor-pointer helper-press"
          >
            <Settings className="w-4 h-4 app-accent-text" />
            <span className="hidden sm:inline">{strings.menuTools}</span>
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

      {/* Link Input */}
      <form
        className="mt-8 w-full"
        onSubmit={(e) => {
          e.preventDefault();
          if (urlInput.trim()) {
            onPrimaryAction();
          } else {
            inputRef.current?.focus();
          }
        }}
      >
        <label htmlFor="helper-link-input" className="sr-only">
          {strings.homeLinkLabel}
        </label>
        <div className="flex items-center gap-2 rounded-3xl app-card border p-2 pl-4 soft-3d-card">
          <input
            ref={inputRef}
            id="helper-link-input"
            type="url"
            inputMode="url"
            value={urlInput}
            onChange={(e) => onUrlChange(e.target.value)}
            placeholder={strings.homeLinkPlaceholder}
            className="flex-1 min-w-0 bg-transparent text-sm sm:text-[15px] placeholder:text-[var(--app-muted)] focus:outline-none py-2.5"
          />
          {urlInput && (
            <button
              type="button"
              onClick={() => onUrlChange('')}
              aria-label={strings.clear}
              className="min-w-[40px] min-h-[40px] rounded-2xl flex items-center justify-center app-muted hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer helper-press shrink-0"
            >
              <X className="w-4 h-4" />
            </button>
          )}
          <button
            type="button"
            onClick={onPaste}
            className="min-h-[44px] px-4 rounded-2xl app-accent-soft text-xs sm:text-sm font-bold flex items-center gap-1.5 cursor-pointer helper-press shrink-0 whitespace-nowrap"
          >
            <ClipboardPaste className="w-4 h-4" />
            <span>{strings.paste}</span>
          </button>
        </div>

        {inputError && (
          <p className="mt-2.5 px-2 text-xs sm:text-sm font-medium text-rose-500">
            {inputError}
          </p>
        )}
        {!inputError && sharedNotice && (
          <p className="mt-2.5 px-2 text-xs sm:text-sm font-medium app-accent-text">
            {sharedNotice}
          </p>
        )}
      </form>

      {/* Quality Version Selector (Original / 8K / 4K / 1080p / 720p / 480p / Audio) */}
      <div className="mt-4">
        <div className="flex items-center justify-between px-1 mb-2">
          <span className="text-xs font-bold app-muted">{strings.qualityLabel}</span>
          {selectedQuality !== 'best' && (
            <span className="text-[11px] font-mono tabular-nums app-accent-text font-semibold">
              {getQualityLabel(strings, selectedQuality)}
            </span>
          )}
        </div>
        <div className="flex items-center gap-1.5 p-1 rounded-2xl app-card border overflow-x-auto soft-3d-card">
          {QUALITY_OPTIONS.map((opt) => {
            const active = selectedQuality === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => onQualityChange(opt.id)}
                className={`min-h-[36px] px-3 rounded-xl text-xs font-semibold whitespace-nowrap shrink-0 cursor-pointer helper-press ${
                  active
                    ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black shadow-sm'
                    : 'app-muted hover:text-[var(--app-text)]'
                }`}
              >
                {getQualityLabel(strings, opt.id)}
              </button>
            );
          })}
        </div>
        {selectedQuality !== 'best' && (
          <p className="mt-2 px-1 text-[11px] leading-snug app-muted">
            {selectedQuality === 'audio' ? strings.videoEngineNote : strings.imageResizeNote}
          </p>
        )}
      </div>

      {/* Hero Centerpiece: Large Circular 3D Download Button + Live Speed */}
      <div className="mt-10 sm:mt-12 flex flex-col items-center">
        <CircularDownloadButton
          mode={orbMode}
          progress={orbProgress}
          label={orbLabel}
          sublabel={orbSublabel}
          onClick={onPrimaryAction}
        />

        <div className="mt-6 text-center">
          <div className="flex flex-wrap items-center justify-center gap-x-3 gap-y-1 text-sm">
            <span className="app-muted">
              {strings.liveSpeed}:{' '}
              <strong className="font-mono tabular-nums font-bold text-[var(--app-text)]">
                {activeCount > 0 ? formatSpeed(totalActiveSpeed) : strings.noActiveSpeed}
              </strong>
            </span>
            {featuredDownload && (orbMode === 'downloading' || orbMode === 'paused') && (
              <>
                <span className="app-muted" aria-hidden="true">·</span>
                <span className="font-mono tabular-nums app-muted">
                  {formatBytes(featuredDownload.receivedBytes)}
                  {featuredDownload.totalBytes ? ` / ${formatBytes(featuredDownload.totalBytes)}` : ''}
                </span>
              </>
            )}
          </div>

          <p className="mt-1.5 text-xs app-muted max-w-xs mx-auto truncate">
            {featuredDownload && (orbMode === 'downloading' || orbMode === 'paused')
              ? featuredDownload.fileName
              : queuedCount > 0
                ? `${queuedCount} ${strings.queuedCount}`
                : strings.readyStatus}
          </p>
        </div>
      </div>
    </div>
  );
};
