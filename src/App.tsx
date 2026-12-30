import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut, User } from 'firebase/auth';
import {
  AI_HUB_SERVICES,
  AiServiceDefinition,
  AiServiceId,
  AppSettings,
  DEFAULT_SETTINGS,
  DownloadItem,
  DownloadQuality,
  NotebookNote,
  QUALITY_OPTIONS,
  ROBOT_ICON_PATH,
  TabId,
  WebAppItem,
} from './types/app';
import { STRINGS } from './i18n/strings';
import {
  classifyFileType,
  extractUrlFromSharedText,
  isHtmlContentType,
  isOnCellularNetwork,
  isUnsupportedVideoPageUrl,
  isValidHttpUrl,
} from './utils/format';
import {
  clearAllFileBlobs,
  deleteFileBlob,
  getFileBlob,
  loadCustomAis,
  loadDownloadMeta,
  loadGithubRepo,
  loadNotes,
  loadSettings,
  loadWebApps,
  saveCustomAis,
  saveDownloadMeta,
  saveFileBlob,
  saveNotes,
  saveSettings,
  saveWebApps,
} from './utils/storage';
import { checkGithubUpdate, ReleaseUpdateInfo } from './utils/appUpdate';
import { auth, googleProvider, testConnection } from './firebase/config';
import {
  loadCloudBundle,
  removeCustomAiRecord,
  removeDownloadRecord,
  removeNotebookNote,
  removeWebAppRecord,
  saveSettingsToCloud,
  setAiHubSessionState,
  upsertCustomAiRecord,
  upsertDownloadRecord,
  upsertNotebookNote,
  upsertWebAppRecord,
} from './firebase/sync';
import { Download, RefreshCw, X } from 'lucide-react';
import { SplashScreen } from './components/SplashScreen';
import { AuthGateScreen } from './components/AuthGateScreen';
import { TopMenuDrawer } from './components/TopMenuDrawer';
import { FloatingPillBottomBar } from './components/FloatingPillBottomBar';
import { HomeScreen } from './features/home/HomeScreen';
import { DownloadsScreen } from './features/downloads/DownloadsScreen';
import { AiHubScreen } from './features/aihub/AiHubScreen';
import { NotebookScreen } from './features/notebook/NotebookScreen';
import { FullScreenWebAppView } from './features/myapps/FullScreenWebAppView';
import { SettingsScreen } from './features/settings/SettingsScreen';
import { VpnScreen } from './features/vpn/VpnScreen';

function makeId(prefix: string): string {
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function guessNameFromUrl(rawUrl: string): string {
  try {
    const parsed = new URL(rawUrl);
    const base = decodeURIComponent(parsed.pathname.split('/').filter(Boolean).pop() || '');
    return base || parsed.hostname;
  } catch {
    return 'download';
  }
}

async function resizeImageBlobIfNeeded(
  blob: Blob,
  mimeType: string,
  quality: DownloadQuality
): Promise<Blob> {
  const option = QUALITY_OPTIONS.find((o) => o.id === quality);
  if (!option?.maxWidth) return blob;
  if (!mimeType.startsWith('image/') || mimeType === 'image/svg+xml' || mimeType === 'image/gif') {
    return blob;
  }

  return new Promise((resolve) => {
    const imgUrl = URL.createObjectURL(blob);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(imgUrl);
      if (img.naturalWidth <= option.maxWidth!) {
        resolve(blob);
        return;
      }
      const scale = option.maxWidth! / img.naturalWidth;
      const canvas = document.createElement('canvas');
      canvas.width = Math.round(img.naturalWidth * scale);
      canvas.height = Math.round(img.naturalHeight * scale);
      const ctx = canvas.getContext('2d');
      if (!ctx) {
        resolve(blob);
        return;
      }
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
      canvas.toBlob(
        (resized) => resolve(resized || blob),
        mimeType === 'image/png' ? 'image/png' : 'image/jpeg',
        0.92
      );
    };
    img.onerror = () => {
      URL.revokeObjectURL(imgUrl);
      resolve(blob);
    };
    img.src = imgUrl;
  });
}

export default function App() {
  const [showSplash, setShowSplash] = useState(() => {
    try {
      return !sessionStorage.getItem('myhelper_session_started');
    } catch {
      return true;
    }
  });
  const [authReady, setAuthReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);
  const [signingIn, setSigningIn] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);

  const [activeTab, setActiveTabState] = useState<TabId>(() => {
    try {
      const saved = sessionStorage.getItem('myhelper_active_tab');
      if (saved && ['home', 'downloads', 'aihub', 'notebook', 'myapps', 'vpn', 'settings'].includes(saved)) {
        return saved as TabId;
      }
    } catch {
      // ignore storage failure
    }
    return 'home';
  });
  const setActiveTab = useCallback((tab: TabId) => {
    setActiveTabState((prev) => {
      if (tab !== prev && tab !== 'home') {
        try {
          window.history.pushState({ myhelperTab: tab }, '');
        } catch {
          // ignore
        }
      }
      return tab;
    });
    try {
      sessionStorage.setItem('myhelper_active_tab', tab);
    } catch {
      // ignore storage failure
    }
  }, []);
  useEffect(() => {
    try {
      sessionStorage.setItem('myhelper_session_started', '1');
    } catch {
      // ignore
    }
  }, []);
  const [menuOpen, setMenuOpen] = useState(false);
  const [settings, setSettings] = useState<AppSettings>(() => loadSettings());
  const [selectedQuality, setSelectedQuality] = useState<DownloadQuality>(
    () => loadSettings().defaultQuality
  );
  const [downloads, setDownloads] = useState<DownloadItem[]>(() => loadDownloadMeta());
  const [webApps, setWebApps] = useState<WebAppItem[]>(() => loadWebApps());
  const [notes, setNotes] = useState<NotebookNote[]>(() => loadNotes());
  const [customAis, setCustomAis] = useState<AiServiceDefinition[]>(() => loadCustomAis());
  const [aiSessions, setAiSessions] = useState<Record<AiServiceId, boolean>>({
    chatgpt: false,
    claude: false,
    perplexity: false,
    gemini: false,
    notebooklm: false,
  });

  const [urlInput, setUrlInput] = useState('');
  const [inputError, setInputError] = useState<string | null>(null);
  const [sharedNotice, setSharedNotice] = useState<string | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [updateModalInfo, setUpdateModalInfo] = useState<ReleaseUpdateInfo | null>(null);
  const [launchedApp, setLaunchedApp] = useState<WebAppItem | null>(null);
  const [launchedAi, setLaunchedAi] = useState<AiServiceDefinition | null>(null);
  const pendingLaunchIdRef = useRef<string | null>(null);
  const [notificationPermission, setNotificationPermission] = useState<
    NotificationPermission | 'unsupported'
  >(() => {
    if (typeof window === 'undefined' || !('Notification' in window)) return 'unsupported';
    return Notification.permission;
  });

  const strings = STRINGS[settings.language];
  const abortControllersRef = useRef<Map<string, AbortController>>(new Map());
  const partialChunksRef = useRef<Map<string, Uint8Array[]>>(new Map());
  const partialBytesRef = useRef<Map<string, number>>(new Map());
  const downloadsRef = useRef<DownloadItem[]>(downloads);
  const settingsRef = useRef<AppSettings>(settings);
  const toastTimerRef = useRef<number | null>(null);

  downloadsRef.current = downloads;
  settingsRef.current = settings;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setToast(null), 3200);
  }, []);

  // Step back through drawer/overlays/tabs on browser or mobile Back press
  useEffect(() => {
    const onPopState = () => {
      if (menuOpen) {
        setMenuOpen(false);
        return;
      }
      if (updateModalInfo) {
        setUpdateModalInfo(null);
        return;
      }
      if (launchedApp) {
        setLaunchedApp(null);
        setLaunchedAi(null);
        return;
      }
      if (activeTab !== 'home') {
        setActiveTabState('home');
        try {
          sessionStorage.setItem('myhelper_active_tab', 'home');
        } catch {
          // ignore
        }
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, [activeTab, launchedApp, menuOpen, updateModalInfo]);

  // Boot Firestore connection check & Google Auth subscription
  useEffect(() => {
    testConnection().catch(() => undefined);

    const unsubscribe = onAuthStateChanged(auth, async (nextUser) => {
      setUser(nextUser);
      setAuthReady(true);

      if (nextUser) {
        try {
          const bundle = await loadCloudBundle(nextUser.uid);
          setSettings(bundle.settings);
          setSelectedQuality(bundle.settings.defaultQuality);
          setWebApps(bundle.webApps);
          setCustomAis(bundle.customAis);
          setAiSessions(bundle.aiSessions);

          // Merge cloud notes with any local notes so offline edits sync safely
          const localNotes = loadNotes();
          const noteMap = new Map<string, NotebookNote>();
          for (const cn of bundle.notes) {
            noteMap.set(cn.id, cn);
          }
          for (const ln of localNotes) {
            const existing = noteMap.get(ln.id);
            if (!existing) {
              noteMap.set(ln.id, ln);
              upsertNotebookNote(nextUser.uid, ln).catch(() => undefined);
            } else if (ln.updatedAt > existing.updatedAt) {
              noteMap.set(ln.id, ln);
              upsertNotebookNote(nextUser.uid, ln).catch(() => undefined);
            }
          }
          setNotes(Array.from(noteMap.values()).sort((a, b) => b.updatedAt - a.updatedAt));

          // Merge cloud history with local IndexedDB blobs so nothing is lost across reinstalls
          const localDownloads = loadDownloadMeta();
          const localMap = new Map(localDownloads.map((item) => [item.id, item]));
          const merged: DownloadItem[] = [];

          for (const cloudItem of bundle.downloads) {
            const local = localMap.get(cloudItem.id);
            let hasLocalBlob = false;
            if (local?.hasBlob) {
              const blob = await getFileBlob(cloudItem.id).catch(() => null);
              hasLocalBlob = Boolean(blob);
            }
            merged.push({
              ...cloudItem,
              hasBlob: hasLocalBlob,
              receivedBytes: hasLocalBlob && local ? local.receivedBytes : cloudItem.receivedBytes,
              status:
                cloudItem.status === 'downloading' || cloudItem.status === 'queued'
                  ? 'paused'
                  : cloudItem.status,
            });
            localMap.delete(cloudItem.id);
          }

          // Keep any local-only items and push them up to cloud
          for (const leftover of localMap.values()) {
            merged.push(leftover);
            upsertDownloadRecord(nextUser.uid, leftover).catch(() => undefined);
          }

          merged.sort((a, b) => b.createdAt - a.createdAt);
          setDownloads(merged);
        } catch (err) {
          console.error('Cloud load error:', err);
        }
      }
    });

    return () => unsubscribe();
  }, []);

  // Apply Light or Refined Dark theme and lang
  useEffect(() => {
    const root = document.documentElement;
    root.lang = settings.language;
    const isDark = settings.themeMode !== 'light';
    root.setAttribute('data-theme-mode', isDark ? 'dark' : 'light');
    root.classList.toggle('dark', isDark);

    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute('content', isDark ? '#090E1A' : '#F2F8FA');
    }
  }, [settings.themeMode, settings.language]);

  const handleCheckUpdates = useCallback(
    async (manualFeedback: boolean) => {
      try {
        if (manualFeedback) showToast(strings.githubChecking);
        const res = await checkGithubUpdate(loadGithubRepo(), strings.versionValue);
        if (res.status === 'no_release') {
          if (manualFeedback) showToast(strings.githubNoReleaseYet);
          return;
        }
        if (res.info.isUpdateAvailable) {
          setUpdateModalInfo(res.info);
          if (
            settingsRef.current.notificationsEnabled &&
            typeof window !== 'undefined' &&
            'Notification' in window &&
            Notification.permission === 'granted'
          ) {
            try {
              new Notification(`${strings.updateDialogTitle} · v${res.info.versionName}`, {
                body: `v${strings.versionValue} → v${res.info.versionName}`,
                icon: ROBOT_ICON_PATH,
              });
            } catch {
              // Ignore notification error
            }
          }
        } else if (manualFeedback) {
          showToast(`${strings.githubUpToDate} (v${res.info.versionName})`);
        }
      } catch {
        if (manualFeedback) showToast(strings.githubCheckFailed);
      }
    },
    [showToast, strings.githubCheckFailed, strings.githubChecking, strings.githubNoReleaseYet, strings.githubUpToDate, strings.updateDialogTitle, strings.versionValue]
  );

  // Automatic startup & foreground release check
  useEffect(() => {
    if (!authReady || !user) return;
    const timer = window.setTimeout(() => {
      handleCheckUpdates(false).catch(() => undefined);
    }, 600);
    const onVisible = () => {
      if (document.visibilityState === 'visible') {
        handleCheckUpdates(false).catch(() => undefined);
      }
    };
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      window.clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [authReady, user, handleCheckUpdates]);

  useEffect(() => {
    saveSettings(settings);
  }, [settings]);

  useEffect(() => {
    saveWebApps(webApps);
  }, [webApps]);

  useEffect(() => {
    saveNotes(notes);
  }, [notes]);

  useEffect(() => {
    saveCustomAis(customAis);
  }, [customAis]);

  useEffect(() => {
    saveDownloadMeta(downloads);
  }, [downloads]);

  useEffect(() => {
    try {
      const params = new URLSearchParams(window.location.search);
      const shared = params.get('url') || params.get('text') || '';
      const extracted = extractUrlFromSharedText(shared);
      if (extracted) {
        setUrlInput(extracted);
        setSharedNotice(STRINGS[loadSettings().language].sharedLinkReceived);
        setActiveTab('downloads');
      }
      const launchId = params.get('launch_app');
      if (launchId) {
        pendingLaunchIdRef.current = launchId;
      }
    } catch {
      // Ignore malformed query
    }
  }, []);

  const allAiServices = useMemo(
    () => [...AI_HUB_SERVICES, ...customAis],
    [customAis]
  );

  // Launch standalone pinned shortcut straight into full-screen view once apps are loaded
  useEffect(() => {
    const targetId = pendingLaunchIdRef.current;
    if (!targetId) return;
    const foundApp = webApps.find((a) => a.id === targetId);
    if (foundApp) {
      pendingLaunchIdRef.current = null;
      setLaunchedAi(null);
      setLaunchedApp(foundApp);
      return;
    }
    const foundAi = allAiServices.find((a) => a.id === targetId);
    if (foundAi) {
      pendingLaunchIdRef.current = null;
      setLaunchedAi(foundAi);
      setLaunchedApp({
        id: foundAi.id,
        name: foundAi.name,
        url: foundAi.url,
        color: foundAi.accentHex,
        iconUrl: foundAi.iconUrl,
        createdAt: Date.now(),
        updatedAt: Date.now(),
      });
    }
  }, [webApps, allAiServices]);

  const updateItem = useCallback((id: string, patch: Partial<DownloadItem>) => {
    setDownloads((prev) =>
      prev.map((item) => (item.id === id ? { ...item, ...patch } : item))
    );
  }, []);

  const handleUpdateSettings = useCallback(
    (patch: Partial<AppSettings>) => {
      setSettings((prev) => {
        const next = { ...prev, ...patch };
        if (patch.defaultQuality) setSelectedQuality(patch.defaultQuality);
        if (user) {
          saveSettingsToCloud(user.uid, next).catch(() => undefined);
        }
        return next;
      });
    },
    [user]
  );

  const notifyCompletion = useCallback((itemName: string) => {
    const s = settingsRef.current;
    const str = STRINGS[s.language];
    if (!s.notificationsEnabled) return;
    if (typeof window === 'undefined' || !('Notification' in window)) return;
    if (Notification.permission !== 'granted') return;
    try {
      new Notification(str.downloadCompleteTitle, {
        body: `${itemName} · ${str.downloadCompleteBody} ${s.downloadFolder}`,
        icon: ROBOT_ICON_PATH,
      });
    } catch {
      // Ignore
    }
  }, []);

  const startDownloadWorker = useCallback(
    async (id: string) => {
      const item = downloadsRef.current.find((d) => d.id === id);
      if (!item || abortControllersRef.current.has(id)) return;

      const controller = new AbortController();
      abortControllersRef.current.set(id, controller);

      const resumeOffset = partialBytesRef.current.get(id) || 0;
      const existingChunks = partialChunksRef.current.get(id) || [];

      updateItem(id, { status: 'downloading', errorMessage: undefined, speedBps: 0 });

      try {
        const headers: Record<string, string> = {};
        if (resumeOffset > 0) headers.Range = `bytes=${resumeOffset}-`;

        const proxyUrl = `/api/download-proxy?url=${encodeURIComponent(item.url)}`;
        const response = await fetch(proxyUrl, { headers, signal: controller.signal });

        if (!response.ok && response.status !== 206) {
          let errMsg = `Server error (${response.status})`;
          try {
            const payload = await response.json();
            if (payload?.error) errMsg = payload.error;
          } catch {
            // Keep default
          }
          throw new Error(errMsg);
        }

        const resolvedNameRaw = response.headers.get('X-Resolved-Filename');
        const resolvedName = resolvedNameRaw ? decodeURIComponent(resolvedNameRaw) : item.fileName;
        const mimeType = (
          response.headers.get('Content-Type') || item.mimeType || 'application/octet-stream'
        )
          .split(';')[0]
          .trim();

        if (isHtmlContentType(mimeType)) {
          response.body?.cancel().catch(() => undefined);
          throw new Error(STRINGS[settingsRef.current.language].htmlWebpageError);
        }

        const acceptsRanges =
          response.headers.get('X-Accept-Ranges') === 'bytes' || response.status === 206;

        let chunks = existingChunks;
        let received = resumeOffset;

        if (resumeOffset > 0 && response.status === 200) {
          chunks = [];
          received = 0;
          partialChunksRef.current.set(id, chunks);
          partialBytesRef.current.set(id, 0);
          showToast(STRINGS[settingsRef.current.language].rangeNotSupportedNote);
        }

        let totalBytes: number | null = item.totalBytes;
        const contentRange = response.headers.get('Content-Range');
        const contentLength = response.headers.get('Content-Length');
        if (contentRange) {
          const m = contentRange.match(/\/(\d+)$/);
          if (m?.[1]) totalBytes = Number(m[1]);
        } else if (contentLength && /^\d+$/.test(contentLength)) {
          totalBytes = response.status === 206 ? received + Number(contentLength) : Number(contentLength);
        }

        const fileType = classifyFileType(mimeType, resolvedName);
        updateItem(id, {
          fileName: resolvedName,
          mimeType,
          fileType,
          totalBytes,
          acceptsRanges,
          receivedBytes: received,
        });

        if (!response.body) throw new Error('Empty response body from server.');

        const reader = response.body.getReader();
        let lastTickTime = performance.now();
        let bytesSinceTick = 0;
        let currentSpeed = 0;

        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value && value.byteLength > 0) {
            chunks.push(value);
            received += value.byteLength;
            bytesSinceTick += value.byteLength;
            partialChunksRef.current.set(id, chunks);
            partialBytesRef.current.set(id, received);

            const now = performance.now();
            const elapsed = now - lastTickTime;
            if (elapsed >= 220) {
              const sampleSpeed = (bytesSinceTick / elapsed) * 1000;
              currentSpeed = currentSpeed === 0 ? sampleSpeed : currentSpeed * 0.55 + sampleSpeed * 0.45;
              lastTickTime = now;
              bytesSinceTick = 0;
              updateItem(id, { receivedBytes: received, speedBps: currentSpeed, totalBytes });
            }
          }
        }

        const blobParts: BlobPart[] = chunks.map((chunk) => chunk.slice().buffer as ArrayBuffer);
        const rawBlob = new Blob(blobParts, { type: mimeType });
        const finalBlob = await resizeImageBlobIfNeeded(rawBlob, mimeType, item.quality);
        await saveFileBlob(id, finalBlob);

        partialChunksRef.current.delete(id);
        partialBytesRef.current.delete(id);
        abortControllersRef.current.delete(id);

        const completedItem: DownloadItem = {
          ...item,
          fileName: resolvedName,
          mimeType,
          fileType,
          status: 'completed',
          receivedBytes: finalBlob.size,
          totalBytes: finalBlob.size,
          speedBps: 0,
          completedAt: Date.now(),
          hasBlob: true,
        };

        updateItem(id, completedItem);
        if (user) {
          upsertDownloadRecord(user.uid, completedItem).catch(() => undefined);
        }

        notifyCompletion(resolvedName);
      } catch (err) {
        abortControllersRef.current.delete(id);
        if (controller.signal.aborted) {
          updateItem(id, { speedBps: 0 });
          return;
        }
        const message = err instanceof Error ? err.message : 'Download failed.';
        const failedItem: DownloadItem = {
          ...item,
          status: 'failed',
          speedBps: 0,
          errorMessage: message,
        };
        updateItem(id, failedItem);
        if (user) {
          upsertDownloadRecord(user.uid, failedItem).catch(() => undefined);
        }
      }
    },
    [notifyCompletion, showToast, updateItem, user]
  );

  useEffect(() => {
    const activeRunning = downloads.filter((d) => d.status === 'downloading').length;
    const capacity = Math.max(0, settings.maxSimultaneous - activeRunning);
    if (capacity <= 0) return;

    const queued = downloads.filter((d) => d.status === 'queued').slice(0, capacity);
    for (const qItem of queued) {
      if (!abortControllersRef.current.has(qItem.id)) {
        startDownloadWorker(qItem.id);
      }
    }
  }, [downloads, settings.maxSimultaneous, startDownloadWorker]);

  const enqueueDownload = useCallback(
    (rawUrl: string) => {
      const cleaned = rawUrl.trim();
      if (!isValidHttpUrl(cleaned)) {
        setInputError(strings.invalidUrlError);
        return;
      }

      if (isUnsupportedVideoPageUrl(cleaned)) {
        setInputError(strings.unsupportedSocialLinkError);
        return;
      }

      if (settings.wifiOnly && isOnCellularNetwork().blocked) {
        setInputError(strings.wifiOnlyBlocked);
        return;
      }

      setInputError(null);
      setSharedNotice(null);

      const guessedName = guessNameFromUrl(cleaned);
      const newItem: DownloadItem = {
        id: makeId('dl'),
        url: cleaned,
        fileName: guessedName,
        mimeType: 'application/octet-stream',
        fileType: classifyFileType('', guessedName),
        quality: selectedQuality,
        totalBytes: null,
        receivedBytes: 0,
        speedBps: 0,
        acceptsRanges: false,
        status: 'queued',
        folder: settings.downloadFolder,
        createdAt: Date.now(),
        hasBlob: false,
      };

      setDownloads((prev) => [newItem, ...prev]);
      if (user) {
        upsertDownloadRecord(user.uid, newItem).catch(() => undefined);
      }
      setUrlInput('');
    },
    [selectedQuality, settings.downloadFolder, settings.wifiOnly, strings.invalidUrlError, strings.unsupportedSocialLinkError, strings.wifiOnlyBlocked, user]
  );

  const handlePause = useCallback(
    (id: string) => {
      const controller = abortControllersRef.current.get(id);
      if (controller) {
        controller.abort();
        abortControllersRef.current.delete(id);
      }
      updateItem(id, { status: 'paused', speedBps: 0 });
    },
    [updateItem]
  );

  const handleResume = useCallback(
    (id: string) => {
      if (settingsRef.current.wifiOnly && isOnCellularNetwork().blocked) {
        showToast(STRINGS[settingsRef.current.language].wifiOnlyBlocked);
        return;
      }
      updateItem(id, { status: 'queued', errorMessage: undefined });
    },
    [showToast, updateItem]
  );

  const handleRetry = useCallback(
    (id: string) => {
      partialChunksRef.current.delete(id);
      partialBytesRef.current.delete(id);
      updateItem(id, {
        status: 'queued',
        receivedBytes: 0,
        speedBps: 0,
        errorMessage: undefined,
      });
    },
    [updateItem]
  );

  const handleCancel = useCallback(
    (id: string) => {
      const controller = abortControllersRef.current.get(id);
      if (controller) {
        controller.abort();
        abortControllersRef.current.delete(id);
      }
      partialChunksRef.current.delete(id);
      partialBytesRef.current.delete(id);
      updateItem(id, { status: 'cancelled', speedBps: 0 });
    },
    [updateItem]
  );

  const handleDeleteDownload = useCallback(
    async (id: string) => {
      const controller = abortControllersRef.current.get(id);
      if (controller) {
        controller.abort();
        abortControllersRef.current.delete(id);
      }
      partialChunksRef.current.delete(id);
      partialBytesRef.current.delete(id);
      setDownloads((prev) => prev.filter((item) => item.id !== id));
      await deleteFileBlob(id).catch(() => undefined);
      if (user) {
        removeDownloadRecord(user.uid, id).catch(() => undefined);
      }
    },
    [user]
  );

  const handleSaveToDevice = useCallback(async (item: DownloadItem) => {
    const blob = await getFileBlob(item.id);
    if (!blob) return;
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = item.fileName;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
  }, []);

  const handleShareDownload = useCallback(
    async (item: DownloadItem) => {
      try {
        const blob = await getFileBlob(item.id);
        if (blob && navigator.canShare) {
          const file = new File([blob], item.fileName, { type: item.mimeType });
          if (navigator.canShare({ files: [file] })) {
            await navigator.share({ title: item.fileName, files: [file] });
            showToast(strings.shareSuccess);
            return;
          }
        }
        if (navigator.share) {
          await navigator.share({ title: item.fileName, url: item.url });
          showToast(strings.shareSuccess);
          return;
        }
      } catch {
        // Fallback below
      }
      try {
        await navigator.clipboard.writeText(item.url);
        showToast(strings.shareLinkCopied);
      } catch {
        showToast(item.url);
      }
    },
    [showToast, strings.shareLinkCopied, strings.shareSuccess]
  );

  const handlePaste = useCallback(async () => {
    setInputError(null);
    setSharedNotice(null);
    try {
      const text = await navigator.clipboard.readText();
      const extracted = extractUrlFromSharedText(text) || text.trim();
      setUrlInput(extracted);
    } catch {
      setInputError(strings.clipboardError);
    }
  }, [strings.clipboardError]);

  const handleGoogleSignIn = async () => {
    setSigningIn(true);
    setAuthError(null);
    try {
      await signInWithPopup(auth, googleProvider);
    } catch {
      setAuthError(strings.authError);
    } finally {
      setSigningIn(false);
    }
  };

  const handleSwitchAccount = async () => {
    try {
      await signInWithPopup(auth, googleProvider);
      showToast(strings.menuCloudSynced);
    } catch {
      // User closed account chooser or cancelled; keep current session intact
    }
  };

  const handleSignOut = async () => {
    abortControllersRef.current.forEach((ctrl) => ctrl.abort());
    abortControllersRef.current.clear();
    await signOut(auth);
  };

  const handleDownloadAndroidZip = async () => {
    const res = await fetch('/api/android-project.zip');
    if (!res.ok) throw new Error('Failed');
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'MyHelper-Phase1-Android.zip';
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
  };

  const handleAddCustomAi = (name: string, url: string, iconUrl?: string) => {
    let domain = url;
    try {
      domain = new URL(url).hostname.replace(/^www\./, '');
    } catch {
      // Fallback to raw url
    }
    const accents = ['#1B8A8F', '#4E8BFF', '#10A37F', '#D97757', '#7C3AED', '#20B8CD'];
    const accentHex = accents[customAis.length % accents.length];
    const item: AiServiceDefinition = {
      id: makeId('ai'),
      name,
      url,
      logoutUrl: url,
      domain,
      accentHex,
      iconUrl,
      isCustom: true,
    };
    setCustomAis((prev) => [...prev, item]);
    if (user) {
      upsertCustomAiRecord(user.uid, item).catch(() => undefined);
    }
  };

  const handleDeleteCustomAi = (id: string) => {
    setCustomAis((prev) => prev.filter((item) => item.id !== id));
    if (user) {
      removeCustomAiRecord(user.uid, id).catch(() => undefined);
    }
  };

  const handleOpenAiService = (svc: AiServiceDefinition) => {
    setAiSessions((prev) => ({ ...prev, [svc.id]: true }));
    if (user) {
      setAiHubSessionState(user.uid, svc.id, true).catch(() => undefined);
    }
    // Open strictly inside My Helper full-screen view instead of leaving the app
    setLaunchedAi(svc);
    setLaunchedApp({
      id: svc.id,
      name: svc.name,
      url: svc.url,
      color: svc.accentHex,
      iconUrl: svc.iconUrl,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    });
    showToast(`${svc.name} ${strings.aiOpenedNotice}`);
  };

  const handleLogoutAiService = (svc: AiServiceDefinition) => {
    setAiSessions((prev) => ({ ...prev, [svc.id]: false }));
    if (user) {
      setAiHubSessionState(user.uid, svc.id, false).catch(() => undefined);
    }
    const link = document.createElement('a');
    link.href = svc.logoutUrl;
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    document.body.appendChild(link);
    link.click();
    link.remove();
    showToast(`${strings.aiLogoutNotice} ${svc.name}`);
  };

  const featuredDownload = useMemo(() => {
    return (
      downloads.find((d) => d.status === 'downloading') ||
      downloads.find((d) => d.status === 'paused') ||
      null
    );
  }, [downloads]);

  const activeCount = downloads.filter((d) => d.status === 'downloading').length;
  const queuedCount = downloads.filter((d) => d.status === 'queued').length;
  const totalActiveSpeed = downloads
    .filter((d) => d.status === 'downloading')
    .reduce((sum, item) => sum + item.speedBps, 0);

  const handleHomePrimaryAction = () => {
    if (urlInput.trim()) {
      enqueueDownload(urlInput);
      return;
    }
    if (featuredDownload) {
      if (featuredDownload.status === 'downloading') {
        handlePause(featuredDownload.id);
      } else if (featuredDownload.status === 'paused') {
        handleResume(featuredDownload.id);
      }
      return;
    }
    setInputError(strings.invalidUrlError);
  };

  const handleRequestNotifications = async (enabled: boolean) => {
    if (!enabled) {
      handleUpdateSettings({ notificationsEnabled: false });
      return;
    }
    if (typeof window === 'undefined' || !('Notification' in window)) {
      setNotificationPermission('unsupported');
      return;
    }
    if (Notification.permission === 'granted') {
      setNotificationPermission('granted');
      handleUpdateSettings({ notificationsEnabled: true });
      return;
    }
    const perm = await Notification.requestPermission();
    setNotificationPermission(perm);
    handleUpdateSettings({ notificationsEnabled: perm === 'granted' });
  };

  const handleClearLocalCache = async () => {
    abortControllersRef.current.forEach((ctrl) => ctrl.abort());
    abortControllersRef.current.clear();
    partialChunksRef.current.clear();
    partialBytesRef.current.clear();
    await clearAllFileBlobs().catch(() => undefined);
    setDownloads((prev) => prev.map((d) => ({ ...d, hasBlob: false })));
    showToast(strings.dataClearedNotice);
  };

  if (showSplash || !authReady) {
    return (
      <SplashScreen
        appName={strings.appName}
        subtitle={strings.splashSubtitle}
        onFinish={() => setShowSplash(false)}
      />
    );
  }

  if (!user) {
    return (
      <AuthGateScreen
        strings={strings}
        language={settings.language}
        onChangeLanguage={(lang) => setSettings((prev) => ({ ...prev, language: lang }))}
        signingIn={signingIn}
        error={authError}
        onGoogleSignIn={handleGoogleSignIn}
      />
    );
  }

  return (
    <div className="min-h-screen w-full app-surface-bg transition-colors duration-200">
      {/* Subtle brand top ambient glow — visible in System & Light, hidden (0) in true black Dark mode */}
      <div
        className="pointer-events-none fixed inset-x-0 top-0 h-[360px] app-ambient-layer transition-opacity duration-200"
        style={{
          background:
            'radial-gradient(65% 80% at 15% 0%, rgba(27, 138, 143, 0.28) 0%, rgba(22, 34, 74, 0.14) 52%, transparent 100%)',
        }}
        aria-hidden="true"
      />

      <main className="relative z-10 min-h-screen">
        {(activeTab === 'home' || activeTab === 'myapps') && (
          <HomeScreen
            strings={strings}
            webApps={webApps}
            activeDownloadsCount={activeCount + queuedCount}
            onAddApp={(name, url, color, iconUrl) => {
              const now = Date.now();
              const item: WebAppItem = {
                id: makeId('app'),
                name,
                url,
                color,
                iconUrl,
                createdAt: now,
                updatedAt: now,
              };
              setWebApps((prev) => [item, ...prev]);
              upsertWebAppRecord(user.uid, item).catch(() => undefined);
            }}
            onUpdateApp={(id, name, url, color, iconUrl) => {
              setWebApps((prev) =>
                prev.map((a) => {
                  if (a.id !== id) return a;
                  const updated: WebAppItem = {
                    ...a,
                    name,
                    url,
                    color,
                    iconUrl: iconUrl ?? a.iconUrl,
                    updatedAt: Date.now(),
                  };
                  upsertWebAppRecord(user.uid, updated).catch(() => undefined);
                  return updated;
                })
              );
            }}
            onDeleteApp={(id) => {
              setWebApps((prev) => prev.filter((a) => a.id !== id));
              removeWebAppRecord(user.uid, id).catch(() => undefined);
            }}
            onLaunchApp={(app) => setLaunchedApp(app)}
            onCheckUpdates={() => handleCheckUpdates(true)}
            onOpenMenu={() => setMenuOpen(true)}
            onOpenSettings={() => setActiveTab('settings')}
            onShowToast={showToast}
          />
        )}

        {activeTab === 'downloads' && (
          <DownloadsScreen
            strings={strings}
            items={downloads}
            urlInput={urlInput}
            onUrlChange={(val) => {
              setUrlInput(val);
              if (inputError) setInputError(null);
            }}
            selectedQuality={selectedQuality}
            onQualityChange={setSelectedQuality}
            inputError={inputError}
            sharedNotice={sharedNotice}
            onPaste={handlePaste}
            onPrimaryAction={handleHomePrimaryAction}
            featuredDownload={featuredDownload}
            totalActiveSpeed={totalActiveSpeed}
            activeCount={activeCount}
            queuedCount={queuedCount}
            onPause={handlePause}
            onResume={handleResume}
            onRetry={handleRetry}
            onCancel={handleCancel}
            onDelete={handleDeleteDownload}
            onSaveToDevice={handleSaveToDevice}
            onShare={handleShareDownload}
            onOpenMenu={() => setMenuOpen(true)}
          />
        )}

        {activeTab === 'aihub' && (
          <AiHubScreen
            strings={strings}
            services={allAiServices}
            sessions={aiSessions}
            onOpenService={handleOpenAiService}
            onLogoutService={handleLogoutAiService}
            onAddCustomAi={handleAddCustomAi}
            onDeleteCustomAi={handleDeleteCustomAi}
            onOpenMenu={() => setMenuOpen(true)}
          />
        )}

        {activeTab === 'notebook' && (
          <NotebookScreen
            strings={strings}
            notes={notes}
            onSaveNote={(note) => {
              setNotes((prev) => {
                const exists = prev.some((n) => n.id === note.id);
                const next = exists
                  ? prev.map((n) => (n.id === note.id ? note : n))
                  : [note, ...prev];
                return next.sort((a, b) => b.updatedAt - a.updatedAt);
              });
              upsertNotebookNote(user.uid, note).catch(() => undefined);
            }}
            onDeleteNote={(id) => {
              setNotes((prev) => prev.filter((n) => n.id !== id));
              removeNotebookNote(user.uid, id).catch(() => undefined);
            }}
            onOpenMenu={() => setMenuOpen(true)}
            onShowToast={showToast}
          />
        )}

        {activeTab === 'vpn' && (
          <VpnScreen strings={strings} onOpenMenu={() => setMenuOpen(true)} />
        )}

        {activeTab === 'settings' && (
          <SettingsScreen
            strings={strings}
            settings={settings}
            user={user}
            onUpdateSettings={handleUpdateSettings}
            onRequestNotifications={handleRequestNotifications}
            onClearLocalCache={handleClearLocalCache}
            onSwitchAccount={handleSwitchAccount}
            onSignOut={handleSignOut}
            onDownloadAndroidZip={handleDownloadAndroidZip}
            onOpenMenu={() => setMenuOpen(true)}
            onBack={() => setActiveTab('home')}
            notificationPermission={notificationPermission}
          />
        )}
      </main>

      {!launchedApp && activeTab !== 'settings' && (
        <FloatingPillBottomBar
          activeTab={activeTab}
          onSelect={setActiveTab}
          strings={strings}
          activeDownloadsCount={activeCount + queuedCount}
        />
      )}

      <TopMenuDrawer
        open={menuOpen}
        onClose={() => setMenuOpen(false)}
        strings={strings}
        user={user}
        activeTab={activeTab}
        onNavigate={setActiveTab}
        onSwitchAccount={handleSwitchAccount}
        onSignOut={handleSignOut}
        onDownloadAndroidZip={() => {
          handleDownloadAndroidZip().catch(() => showToast(strings.androidZipError));
        }}
      />

      {launchedApp && (
        <FullScreenWebAppView
          app={launchedApp}
          strings={strings}
          onExit={() => {
            setLaunchedApp(null);
            setLaunchedAi(null);
          }}
          onLogout={
            launchedAi
              ? () => {
                  handleLogoutAiService(launchedAi);
                  setLaunchedApp(null);
                  setLaunchedAi(null);
                }
              : undefined
          }
          logoutLabel={strings.aiLogout}
          noteText={launchedAi ? strings.aiInAppBlockedNote : strings.webViewBlockedNote}
        />
      )}

      {updateModalInfo && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => setUpdateModalInfo(null)}
        >
          <div
            className="w-full max-w-md rounded-3xl app-card border p-6 soft-3d-card animate-page-enter"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-10 h-10 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
                  <RefreshCw className="w-5 h-5" />
                </div>
                <div className="min-w-0">
                  <h2 className="text-lg font-extrabold truncate">{strings.updateDialogTitle}</h2>
                  <p className="text-xs font-bold app-accent-text font-mono">
                    v{strings.versionValue} → v{updateModalInfo.versionName}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setUpdateModalInfo(null)}
                aria-label={strings.close}
                className="w-9 h-9 rounded-2xl flex items-center justify-center app-muted cursor-pointer helper-press"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-4 rounded-2xl app-surface-bg border border-[var(--app-border)] p-3.5">
              <div className="text-[11px] font-bold app-muted mb-1">{strings.updateReleaseNotes}</div>
              <p className="text-xs whitespace-pre-wrap leading-relaxed max-h-48 overflow-y-auto">
                {updateModalInfo.releaseNotes || strings.updateNoNotes}
              </p>
            </div>

            <div className="mt-5 flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setUpdateModalInfo(null)}
                className="min-h-[44px] px-4 rounded-2xl text-sm font-semibold app-muted cursor-pointer helper-press"
              >
                {strings.updateLater}
              </button>
              <a
                href={updateModalInfo.apkUrl}
                target="_blank"
                rel="noopener noreferrer"
                onClick={() => setUpdateModalInfo(null)}
                className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold inline-flex items-center gap-2 cursor-pointer helper-press shadow-lg"
              >
                <Download className="w-4 h-4" />
                <span>{strings.githubDownloadApk}</span>
              </a>
            </div>
          </div>
        </div>
      )}

      {toast && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-28 left-1/2 -translate-x-1/2 z-50 px-4 py-2.5 rounded-2xl app-card border text-xs sm:text-sm font-medium shadow-2xl max-w-[90vw] text-center"
        >
          {toast}
        </div>
      )}
    </div>
  );
}
