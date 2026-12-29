import {
  AiServiceDefinition,
  AppSettings,
  DEFAULT_SETTINGS,
  DownloadItem,
  DownloadQuality,
  NotebookNote,
  WebAppItem,
} from '../types/app';

const SETTINGS_KEY = 'myhelper_settings_v1';
const WEBS_KEY = 'myhelper_webapps_v1';
const DOWNLOADS_META_KEY = 'myhelper_downloads_meta_v1';
const NOTES_KEY = 'myhelper_notes_v1';

const DB_NAME = 'myhelper_files_db';
const DB_VERSION = 1;
const STORE_BLOBS = 'blobs';

function openFileDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_BLOBS)) {
        db.createObjectStore(STORE_BLOBS);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function saveFileBlob(id: string, blob: Blob): Promise<void> {
  const db = await openFileDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_BLOBS, 'readwrite');
    tx.objectStore(STORE_BLOBS).put(blob, id);
    tx.oncomplete = () => {
      db.close();
      resolve();
    };
    tx.onerror = () => {
      db.close();
      reject(tx.error);
    };
  });
}

export async function getFileBlob(id: string): Promise<Blob | null> {
  const db = await openFileDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_BLOBS, 'readonly');
    const req = tx.objectStore(STORE_BLOBS).get(id);
    req.onsuccess = () => {
      db.close();
      resolve((req.result as Blob) || null);
    };
    req.onerror = () => {
      db.close();
      reject(req.error);
    };
  });
}

export async function deleteFileBlob(id: string): Promise<void> {
  const db = await openFileDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_BLOBS, 'readwrite');
    tx.objectStore(STORE_BLOBS).delete(id);
    tx.oncomplete = () => {
      db.close();
      resolve();
    };
    tx.onerror = () => {
      db.close();
      reject(tx.error);
    };
  });
}

export async function clearAllFileBlobs(): Promise<void> {
  const db = await openFileDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_BLOBS, 'readwrite');
    tx.objectStore(STORE_BLOBS).clear();
    tx.oncomplete = () => {
      db.close();
      resolve();
    };
    tx.onerror = () => {
      db.close();
      reject(tx.error);
    };
  });
}

const VALID_QUALITIES = new Set<DownloadQuality>([
  'best', '8k', '4k', '1080p', '720p', '480p', 'audio',
]);

export function loadSettings(): AppSettings {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    const parsed = JSON.parse(raw) as Partial<AppSettings>;
    const maxSim =
      parsed.maxSimultaneous === 1 || parsed.maxSimultaneous === 2 || parsed.maxSimultaneous === 3
        ? parsed.maxSimultaneous
        : DEFAULT_SETTINGS.maxSimultaneous;
    const quality =
      typeof parsed.defaultQuality === 'string' && VALID_QUALITIES.has(parsed.defaultQuality as DownloadQuality)
        ? (parsed.defaultQuality as DownloadQuality)
        : DEFAULT_SETTINGS.defaultQuality;
    return {
      language: parsed.language === 'bn' ? 'bn' : 'en',
      themeMode:
        parsed.themeMode === 'light' || parsed.themeMode === 'dark' || parsed.themeMode === 'system'
          ? parsed.themeMode
          : DEFAULT_SETTINGS.themeMode,
      downloadFolder:
        typeof parsed.downloadFolder === 'string' && parsed.downloadFolder.trim()
          ? parsed.downloadFolder.trim()
          : DEFAULT_SETTINGS.downloadFolder,
      wifiOnly: Boolean(parsed.wifiOnly),
      maxSimultaneous: maxSim,
      notificationsEnabled: Boolean(parsed.notificationsEnabled),
      defaultQuality: quality,
    };
  } catch {
    return DEFAULT_SETTINGS;
  }
}

export function saveSettings(settings: AppSettings): void {
  try {
    localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
  } catch {
    // Ignore storage quota errors
  }
}

export function loadWebApps(): WebAppItem[] {
  try {
    const raw = localStorage.getItem(WEBS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveWebApps(apps: WebAppItem[]): void {
  try {
    localStorage.setItem(WEBS_KEY, JSON.stringify(apps));
  } catch {
    // Ignore storage quota errors
  }
}

const CUSTOM_AIS_KEY = 'myhelper_custom_ais_v1';
const AI_LOGOS_CACHE_KEY = 'myhelper_ai_logos_v1';

export function loadCustomAis(): AiServiceDefinition[] {
  try {
    const raw = localStorage.getItem(CUSTOM_AIS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveCustomAis(items: AiServiceDefinition[]): void {
  try {
    localStorage.setItem(CUSTOM_AIS_KEY, JSON.stringify(items));
  } catch {
    // Ignore storage quota errors
  }
}

export function loadAiLogoCache(): Record<string, string> {
  try {
    const raw = localStorage.getItem(AI_LOGOS_CACHE_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw);
    return parsed && typeof parsed === 'object' ? (parsed as Record<string, string>) : {};
  } catch {
    return {};
  }
}

export function saveAiLogoCache(cache: Record<string, string>): void {
  try {
    localStorage.setItem(AI_LOGOS_CACHE_KEY, JSON.stringify(cache));
  } catch {
    // Ignore storage quota errors
  }
}

export function loadDownloadMeta(): DownloadItem[] {
  try {
    const raw = localStorage.getItem(DOWNLOADS_META_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as DownloadItem[];
    if (!Array.isArray(parsed)) return [];
    return parsed.map((item) => ({
      ...item,
      quality:
        typeof item.quality === 'string' && VALID_QUALITIES.has(item.quality as DownloadQuality)
          ? item.quality
          : 'best',
      status: item.status === 'downloading' || item.status === 'queued' ? 'paused' : item.status,
      speedBps: item.status === 'downloading' || item.status === 'queued' ? 0 : item.speedBps,
    }));
  } catch {
    return [];
  }
}

export function saveDownloadMeta(items: DownloadItem[]): void {
  try {
    localStorage.setItem(DOWNLOADS_META_KEY, JSON.stringify(items));
  } catch {
    // Ignore storage quota errors
  }
}

const GITHUB_REPO_KEY = 'myhelper_github_repo_v1';

export function loadGithubRepo(): string {
  try {
    return localStorage.getItem(GITHUB_REPO_KEY) || '';
  } catch {
    return '';
  }
}

export function saveGithubRepo(repo: string): void {
  try {
    localStorage.setItem(GITHUB_REPO_KEY, repo.trim());
  } catch {
    // Ignore storage quota errors
  }
}

export function loadNotes(): NotebookNote[] {
  try {
    const raw = localStorage.getItem(NOTES_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as NotebookNote[]) : [];
  } catch {
    return [];
  }
}

export function saveNotes(notes: NotebookNote[]): void {
  try {
    localStorage.setItem(NOTES_KEY, JSON.stringify(notes));
  } catch {
    // Ignore storage quota errors
  }
}

export async function clearAllAppData(): Promise<void> {
  try {
    localStorage.removeItem(SETTINGS_KEY);
    localStorage.removeItem(WEBS_KEY);
    localStorage.removeItem(DOWNLOADS_META_KEY);
    localStorage.removeItem(CUSTOM_AIS_KEY);
    localStorage.removeItem(AI_LOGOS_CACHE_KEY);
    localStorage.removeItem(GITHUB_REPO_KEY);
    localStorage.removeItem(NOTES_KEY);
  } catch {
    // Ignore
  }
  await clearAllFileBlobs().catch(() => undefined);
}
