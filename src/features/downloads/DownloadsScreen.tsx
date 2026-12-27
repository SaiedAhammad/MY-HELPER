import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  Cloud,
  Download,
  ExternalLink,
  File,
  FileText,
  Film,
  Image as ImageIcon,
  Menu,
  Pause,
  Play,
  RotateCcw,
  Search,
  Share2,
  Trash2,
  X,
} from 'lucide-react';
import { DownloadItem, DownloadType } from '../../types/app';
import { getQualityLabel, StringResources } from '../../i18n/strings';
import { formatBytes, formatSpeed } from '../../utils/format';
import { getFileBlob } from '../../utils/storage';
import { ConfirmDialog } from '../../components/ConfirmDialog';

interface DownloadsScreenProps {
  strings: StringResources;
  items: DownloadItem[];
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onRetry: (id: string) => void;
  onCancel: (id: string) => void;
  onDelete: (id: string) => void;
  onSaveToDevice: (item: DownloadItem) => void;
  onShare: (item: DownloadItem) => void;
  onOpenMenu: () => void;
}

type FilterValue = 'all' | DownloadType;

export const DownloadsScreen: React.FC<DownloadsScreenProps> = ({
  strings,
  items,
  onPause,
  onResume,
  onRetry,
  onCancel,
  onDelete,
  onSaveToDevice,
  onShare,
  onOpenMenu,
}) => {
  const [searchQuery, setSearchQuery] = useState('');
  const [filterType, setFilterType] = useState<FilterValue>('all');
  const [deleteTarget, setDeleteTarget] = useState<DownloadItem | null>(null);
  const [previewItem, setPreviewItem] = useState<DownloadItem | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [thumbUrls, setThumbUrls] = useState<Record<string, string>>({});

  useEffect(() => {
    let cancelled = false;
    const imageItems = items.filter(
      (i) => i.status === 'completed' && i.fileType === 'image' && i.hasBlob
    );

    const loadThumbs = async () => {
      const next: Record<string, string> = {};
      for (const item of imageItems) {
        if (thumbUrls[item.id]) {
          next[item.id] = thumbUrls[item.id];
          continue;
        }
        try {
          const blob = await getFileBlob(item.id);
          if (blob && !cancelled) {
            next[item.id] = URL.createObjectURL(blob);
          }
        } catch {
          // Skip missing blob
        }
      }
      if (!cancelled && Object.keys(next).length > 0) {
        setThumbUrls((prev) => ({ ...prev, ...next }));
      }
    };

    loadThumbs();
    return () => {
      cancelled = true;
    };
  }, [items]);

  useEffect(() => {
    if (!previewItem) {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
        setPreviewUrl(null);
      }
      return;
    }

    let active = true;
    getFileBlob(previewItem.id)
      .then((blob) => {
        if (!active || !blob) return;
        setPreviewUrl(URL.createObjectURL(blob));
      })
      .catch(() => undefined);

    return () => {
      active = false;
    };
  }, [previewItem]);

  useEffect(() => {
    return () => {
      Object.values(thumbUrls).forEach((u) => URL.revokeObjectURL(u));
    };
  }, []);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return items.filter((item) => {
      if (filterType !== 'all' && item.fileType !== filterType) return false;
      if (q && !item.fileName.toLowerCase().includes(q) && !item.url.toLowerCase().includes(q)) {
        return false;
      }
      return true;
    });
  }, [items, searchQuery, filterType]);

  const activeItems = filtered.filter(
    (i) => i.status === 'downloading' || i.status === 'queued' || i.status === 'paused'
  );
  const finishedItems = filtered.filter(
    (i) => i.status === 'completed' || i.status === 'failed' || i.status === 'cancelled'
  );

  const filters: Array<{ value: FilterValue; label: string }> = [
    { value: 'all', label: strings.filterAll },
    { value: 'image', label: strings.filterImage },
    { value: 'media', label: strings.filterMedia },
    { value: 'document', label: strings.filterDocument },
    { value: 'other', label: strings.filterOther },
  ];

  const renderTypeIcon = (item: DownloadItem) => {
    if (item.status === 'completed' && item.fileType === 'image' && thumbUrls[item.id]) {
      return (
        <img
          src={thumbUrls[item.id]}
          alt={item.fileName}
          className="w-12 h-12 rounded-2xl object-cover shrink-0 border border-[var(--app-border)]"
        />
      );
    }

    const icon =
      item.fileType === 'image' ? (
        <ImageIcon className="w-5 h-5" />
      ) : item.fileType === 'media' ? (
        <Film className="w-5 h-5" />
      ) : item.fileType === 'document' ? (
        <FileText className="w-5 h-5" />
      ) : (
        <File className="w-5 h-5" />
      );

    return (
      <div className="w-12 h-12 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
        {icon}
      </div>
    );
  };

  const renderStatusText = (item: DownloadItem) => {
    switch (item.status) {
      case 'queued':
        return (
          <span className="inline-flex items-center gap-1 app-muted">
            <Clock className="w-3.5 h-3.5" />
            {strings.statusQueued}
          </span>
        );
      case 'downloading':
        return (
          <span className="inline-flex items-center gap-1 app-accent-text font-medium">
            <Download className="w-3.5 h-3.5" />
            {strings.statusDownloading}
          </span>
        );
      case 'paused':
        return (
          <span className="inline-flex items-center gap-1 text-amber-500 font-medium">
            <Pause className="w-3.5 h-3.5" />
            {strings.statusPaused}
          </span>
        );
      case 'completed':
        return (
          <span className="inline-flex items-center gap-1 text-emerald-500 font-medium">
            {item.hasBlob ? <CheckCircle2 className="w-3.5 h-3.5" /> : <Cloud className="w-3.5 h-3.5" />}
            {strings.statusCompleted}
          </span>
        );
      case 'failed':
        return (
          <span className="inline-flex items-center gap-1 text-rose-500 font-medium">
            <AlertCircle className="w-3.5 h-3.5" />
            {strings.statusFailed}
          </span>
        );
      default:
        return <span className="app-muted">{strings.statusCancelled}</span>;
    }
  };

  const renderCard = (item: DownloadItem) => {
    const percent =
      item.totalBytes && item.totalBytes > 0
        ? Math.min(100, Math.round((item.receivedBytes / item.totalBytes) * 100))
        : null;

    return (
      <article key={item.id} className="rounded-3xl app-card border p-4 soft-3d-card">
        <div className="flex items-start gap-3.5">
          {renderTypeIcon(item)}
          <div className="min-w-0 flex-1">
            <h3 className="text-sm sm:text-[15px] font-bold truncate">{item.fileName}</h3>
            <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs app-muted">
              {renderStatusText(item)}
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">
                {getQualityLabel(strings, item.quality)}
              </span>
              <span aria-hidden="true">·</span>
              <span className="font-mono tabular-nums">
                {item.status === 'completed'
                  ? formatBytes(item.totalBytes ?? item.receivedBytes)
                  : `${formatBytes(item.receivedBytes)}${item.totalBytes ? ` / ${formatBytes(item.totalBytes)}` : ''}`}
              </span>
              {item.status === 'downloading' && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="font-mono tabular-nums app-accent-text">
                    {formatSpeed(item.speedBps)}
                  </span>
                </>
              )}
              {percent !== null && item.status !== 'completed' && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="font-mono tabular-nums">{percent}%</span>
                </>
              )}
            </div>

            {item.status === 'completed' && !item.hasBlob && (
              <p className="mt-1.5 text-[11px] app-muted">{strings.cloudRecordOnlyNote}</p>
            )}
            {item.errorMessage && (
              <p className="mt-1.5 text-xs text-rose-500">{item.errorMessage}</p>
            )}
          </div>
        </div>

        {(item.status === 'downloading' || item.status === 'paused' || item.status === 'queued') && (
          <div className="mt-3 h-1.5 w-full rounded-full bg-black/10 dark:bg-white/12 overflow-hidden">
            <div
              className={`h-full rounded-full transition-all duration-150 ${
                item.status === 'paused' ? 'bg-amber-500' : 'bg-[#147D83] dark:bg-[#7FF0E8]'
              }`}
              style={{ width: `${percent !== null ? percent : item.status === 'downloading' ? 32 : 0}%` }}
            />
          </div>
        )}

        <div className="mt-3.5 pt-3 border-t border-[var(--app-border)] flex flex-wrap items-center gap-2">
          {item.status === 'downloading' && (
            <button
              type="button"
              onClick={() => onPause(item.id)}
              className="min-h-[40px] px-3.5 rounded-2xl app-accent-soft text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <Pause className="w-3.5 h-3.5" />
              {strings.actionPause}
            </button>
          )}
          {(item.status === 'paused' || item.status === 'queued') && (
            <button
              type="button"
              onClick={() => onResume(item.id)}
              className="min-h-[40px] px-3.5 rounded-2xl app-accent-soft text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <Play className="w-3.5 h-3.5" />
              {strings.actionResume}
            </button>
          )}
          {(item.status === 'failed' || item.status === 'cancelled') && (
            <button
              type="button"
              onClick={() => onRetry(item.id)}
              className="min-h-[40px] px-3.5 rounded-2xl app-accent-soft text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              {strings.actionRetry}
            </button>
          )}
          {(item.status === 'downloading' || item.status === 'paused' || item.status === 'queued') && (
            <button
              type="button"
              onClick={() => onCancel(item.id)}
              className="min-h-[40px] px-3.5 rounded-2xl app-muted hover:bg-white/10 text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <X className="w-3.5 h-3.5" />
              {strings.actionCancel}
            </button>
          )}

          {item.status === 'completed' && !item.hasBlob && (
            <button
              type="button"
              onClick={() => onRetry(item.id)}
              className="min-h-[40px] px-3.5 rounded-2xl app-accent-soft text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
            >
              <Download className="w-3.5 h-3.5" />
              {strings.actionRedownload}
            </button>
          )}

          {item.status === 'completed' && item.hasBlob && (
            <>
              <button
                type="button"
                onClick={() => setPreviewItem(item)}
                className="min-h-[40px] px-3.5 rounded-2xl app-accent-soft text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
              >
                <ExternalLink className="w-3.5 h-3.5" />
                {strings.actionOpen}
              </button>
              <button
                type="button"
                onClick={() => onSaveToDevice(item)}
                className="min-h-[40px] px-3.5 rounded-2xl hover:bg-black/5 dark:hover:bg-white/10 text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
              >
                <Download className="w-3.5 h-3.5" />
                {strings.actionSaveDevice}
              </button>
              <button
                type="button"
                onClick={() => onShare(item)}
                className="min-h-[40px] px-3.5 rounded-2xl hover:bg-black/5 dark:hover:bg-white/10 text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
              >
                <Share2 className="w-3.5 h-3.5" />
                {strings.actionShare}
              </button>
            </>
          )}

          <button
            type="button"
            onClick={() => setDeleteTarget(item)}
            className="min-h-[40px] px-3 rounded-2xl text-rose-500 hover:bg-rose-500/10 text-xs font-semibold flex items-center gap-1.5 ml-auto cursor-pointer helper-press"
          >
            <Trash2 className="w-3.5 h-3.5" />
            {strings.actionDelete}
          </button>
        </div>
      </article>
    );
  };

  return (
    <div className="w-full max-w-4xl mx-auto px-4 sm:px-6 pt-5 pb-32 animate-page-enter">
      <header className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-[28px] font-extrabold tracking-tight">
            {strings.downloadsTitle}
          </h1>
          <p className="mt-1 text-xs app-muted">{strings.storageSavedNote}</p>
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

      <div className="mt-5 relative">
        <Search className="w-4 h-4 app-muted absolute left-4 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="search"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder={strings.searchPlaceholder}
          className="w-full min-h-[46px] pl-11 pr-4 rounded-2xl app-card border text-sm placeholder:text-[var(--app-muted)] soft-3d-card"
        />
      </div>

      <div className="mt-3 flex items-center gap-1.5 p-1 rounded-2xl app-card border overflow-x-auto">
        {filters.map((f) => {
          const active = filterType === f.value;
          return (
            <button
              key={f.value}
              type="button"
              onClick={() => setFilterType(f.value)}
              className={`min-h-[38px] px-4 rounded-xl text-xs font-semibold whitespace-nowrap shrink-0 cursor-pointer helper-press ${
                active
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black shadow-sm'
                  : 'app-muted hover:text-[var(--app-text)]'
              }`}
            >
              {f.label}
            </button>
          );
        })}
      </div>

      <section className="mt-7">
        <h2 className="text-sm font-bold px-1 flex items-center gap-2">
          <span>{strings.activeSection}</span>
          <span className="font-mono tabular-nums text-xs app-muted">{activeItems.length}</span>
        </h2>
        <div className="mt-3 space-y-3">
          {activeItems.length > 0 ? (
            activeItems.map(renderCard)
          ) : (
            <p className="rounded-3xl app-card border px-5 py-6 text-sm app-muted">
              {searchQuery || filterType !== 'all'
                ? strings.noSearchResults
                : strings.noActiveDownloads}
            </p>
          )}
        </div>
      </section>

      <section className="mt-8">
        <h2 className="text-sm font-bold px-1 flex items-center gap-2">
          <span>{strings.finishedSection}</span>
          <span className="font-mono tabular-nums text-xs app-muted">{finishedItems.length}</span>
        </h2>
        <div className="mt-3 space-y-3">
          {finishedItems.length > 0 ? (
            finishedItems.map(renderCard)
          ) : (
            <p className="rounded-3xl app-card border px-5 py-6 text-sm app-muted">
              {searchQuery || filterType !== 'all'
                ? strings.noSearchResults
                : strings.noFinishedDownloads}
            </p>
          )}
        </div>
      </section>

      {previewItem && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-md p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setPreviewItem(null)}
        >
          <div
            className="w-full max-w-2xl rounded-3xl app-card border p-5 soft-3d-card flex flex-col max-h-[88vh]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between gap-3">
              <h3 className="text-base font-bold truncate">{previewItem.fileName}</h3>
              <button
                type="button"
                onClick={() => setPreviewItem(null)}
                aria-label={strings.close}
                className="min-w-[40px] min-h-[40px] rounded-2xl flex items-center justify-center app-muted hover:bg-white/10 cursor-pointer helper-press"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="mt-4 flex-1 overflow-auto flex items-center justify-center rounded-2xl app-surface-bg p-3 min-h-[200px]">
              {previewUrl && previewItem.fileType === 'image' ? (
                <img src={previewUrl} alt={previewItem.fileName} className="max-h-[60vh] w-auto rounded-xl object-contain" />
              ) : previewUrl && previewItem.mimeType.startsWith('video/') ? (
                <video src={previewUrl} controls className="max-h-[60vh] w-full rounded-xl" />
              ) : previewUrl && previewItem.mimeType.startsWith('audio/') ? (
                <audio src={previewUrl} controls className="w-full max-w-md" />
              ) : previewUrl && previewItem.mimeType === 'application/pdf' ? (
                <iframe src={previewUrl} title={previewItem.fileName} className="w-full h-[60vh] rounded-xl bg-white" />
              ) : (
                <p className="text-sm text-center app-muted max-w-sm">{strings.previewUnavailable}</p>
              )}
            </div>
            <div className="mt-4 flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => onShare(previewItem)}
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold hover:bg-white/10 cursor-pointer helper-press"
              >
                {strings.actionShare}
              </button>
              <button
                type="button"
                onClick={() => onSaveToDevice(previewItem)}
                className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-semibold cursor-pointer helper-press"
              >
                {strings.actionSaveDevice}
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={strings.deleteDownloadTitle}
        body={strings.deleteDownloadBody}
        confirmLabel={strings.confirmDelete}
        cancelLabel={strings.cancel}
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) onDelete(deleteTarget.id);
          setDeleteTarget(null);
        }}
      />
    </div>
  );
};
