import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore';
import { auth, db, handleFirestoreError, OperationType } from './config';
import {
  AiServiceDefinition,
  AiServiceId,
  AppSettings,
  DEFAULT_SETTINGS,
  DownloadItem,
  DownloadQuality,
  WebAppItem,
} from '../types/app';

export interface CloudUserBundle {
  settings: AppSettings;
  downloads: DownloadItem[];
  webApps: WebAppItem[];
  customAis: AiServiceDefinition[];
  aiSessions: Record<AiServiceId, boolean>;
}

const VALID_QUALITIES = new Set<DownloadQuality>([
  'best', '8k', '4k', '1080p', '720p', '480p', 'audio',
]);

function safeQuality(q: unknown): DownloadQuality {
  return typeof q === 'string' && VALID_QUALITIES.has(q as DownloadQuality)
    ? (q as DownloadQuality)
    : 'best';
}

function safeId(raw: string): string {
  return raw.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 128) || 'item';
}

export async function ensureUserProfile(
  uid: string,
  displayName: string | null,
  email: string | null,
  photoURL: string | null
): Promise<AppSettings> {
  const path = `users/${uid}`;
  const ref = doc(db, 'users', uid);
  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const data = snap.data();
      return {
        language: data.language === 'bn' ? 'bn' : 'en',
        themeMode:
          data.themeMode === 'light' || data.themeMode === 'dark' || data.themeMode === 'system'
            ? data.themeMode
            : DEFAULT_SETTINGS.themeMode,
        downloadFolder:
          typeof data.downloadFolder === 'string' && data.downloadFolder.trim()
            ? data.downloadFolder.slice(0, 120)
            : DEFAULT_SETTINGS.downloadFolder,
        wifiOnly: Boolean(data.wifiOnly),
        maxSimultaneous:
          data.maxSimultaneous === 1 || data.maxSimultaneous === 2 || data.maxSimultaneous === 3
            ? data.maxSimultaneous
            : DEFAULT_SETTINGS.maxSimultaneous,
        notificationsEnabled: Boolean(data.notificationsEnabled),
        defaultQuality: safeQuality(data.defaultQuality),
      };
    }

    const payload: Record<string, unknown> = {
      uid,
      language: DEFAULT_SETTINGS.language,
      themeMode: DEFAULT_SETTINGS.themeMode,
      downloadFolder: DEFAULT_SETTINGS.downloadFolder,
      wifiOnly: DEFAULT_SETTINGS.wifiOnly,
      maxSimultaneous: DEFAULT_SETTINGS.maxSimultaneous,
      notificationsEnabled: DEFAULT_SETTINGS.notificationsEnabled,
      defaultQuality: DEFAULT_SETTINGS.defaultQuality,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (displayName) payload.displayName = displayName.slice(0, 120);
    if (email) payload.email = email.slice(0, 200);
    if (photoURL) payload.photoURL = photoURL.slice(0, 1000);

    await setDoc(ref, payload);
    return DEFAULT_SETTINGS;
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
  }
}

export async function saveSettingsToCloud(uid: string, settings: AppSettings): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const path = `users/${uid}`;
  try {
    await updateDoc(doc(db, 'users', uid), {
      language: settings.language,
      themeMode: settings.themeMode,
      downloadFolder: settings.downloadFolder.trim().slice(0, 120) || 'Downloads/MyHelper',
      wifiOnly: Boolean(settings.wifiOnly),
      maxSimultaneous: settings.maxSimultaneous,
      notificationsEnabled: Boolean(settings.notificationsEnabled),
      defaultQuality: safeQuality(settings.defaultQuality),
      updatedAt: serverTimestamp(),
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.UPDATE, path);
  }
}

export async function loadCloudBundle(uid: string): Promise<CloudUserBundle> {
  const settings = await ensureUserProfile(
    uid,
    auth.currentUser?.displayName || null,
    auth.currentUser?.email || null,
    auth.currentUser?.photoURL || null
  );

  const downloadsPath = `users/${uid}/downloads`;
  let downloads: DownloadItem[] = [];
  try {
    const q = query(
      collection(db, 'users', uid, 'downloads'),
      where('ownerId', '==', uid),
      limit(100)
    );
    const snap = await getDocs(q);
    downloads = snap.docs
      .map((d) => {
        const data = d.data();
        return {
          id: d.id,
          url: String(data.url || ''),
          fileName: String(data.fileName || 'download'),
          mimeType: String(data.mimeType || 'application/octet-stream'),
          fileType: data.fileType || 'other',
          quality: safeQuality(data.quality),
          totalBytes: typeof data.totalBytes === 'number' ? data.totalBytes : null,
          receivedBytes: typeof data.totalBytes === 'number' ? data.totalBytes : 0,
          speedBps: 0,
          acceptsRanges: false,
          status: data.status || 'completed',
          folder: String(data.folder || 'Downloads/MyHelper'),
          createdAt: data.createdAt?.toMillis?.() || Date.now(),
          completedAt: data.status === 'completed' ? data.updatedAt?.toMillis?.() : undefined,
          hasBlob: false,
        } as DownloadItem;
      })
      .sort((a, b) => b.createdAt - a.createdAt);
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, downloadsPath);
  }

  const webAppsPath = `users/${uid}/webapps`;
  let webApps: WebAppItem[] = [];
  try {
    const q = query(
      collection(db, 'users', uid, 'webapps'),
      where('ownerId', '==', uid),
      limit(100)
    );
    const snap = await getDocs(q);
    webApps = snap.docs
      .map((d) => {
        const data = d.data();
        return {
          id: d.id,
          name: String(data.name || ''),
          url: String(data.url || ''),
          color: String(data.color || '#1B8A8F'),
          iconUrl: typeof data.iconUrl === 'string' ? data.iconUrl : undefined,
          createdAt: data.createdAt?.toMillis?.() || Date.now(),
          updatedAt: data.updatedAt?.toMillis?.() || Date.now(),
        } as WebAppItem;
      })
      .sort((a, b) => b.updatedAt - a.updatedAt);
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, webAppsPath);
  }

  const customAiPath = `users/${uid}/custom_ai`;
  let customAis: AiServiceDefinition[] = [];
  try {
    const q = query(
      collection(db, 'users', uid, 'custom_ai'),
      where('ownerId', '==', uid),
      limit(100)
    );
    const snap = await getDocs(q);
    customAis = snap.docs
      .map((d) => {
        const data = d.data();
        const rawUrl = String(data.url || '');
        let domain = rawUrl;
        try {
          domain = new URL(rawUrl).hostname.replace(/^www\./, '');
        } catch {
          // Keep rawUrl fallback
        }
        return {
          id: d.id,
          name: String(data.name || ''),
          url: rawUrl,
          logoutUrl: rawUrl,
          domain,
          accentHex: String(data.accentHex || '#1B8A8F'),
          iconUrl: typeof data.iconUrl === 'string' ? data.iconUrl : undefined,
          isCustom: true,
        } as AiServiceDefinition;
      })
      .sort((a, b) => a.name.localeCompare(b.name));
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, customAiPath);
  }

  const aiPath = `users/${uid}/aihub`;
  const aiSessions: Record<AiServiceId, boolean> = {
    chatgpt: false,
    claude: false,
    perplexity: false,
    gemini: false,
    notebooklm: false,
  };
  try {
    const q = query(
      collection(db, 'users', uid, 'aihub'),
      where('ownerId', '==', uid),
      limit(100)
    );
    const snap = await getDocs(q);
    snap.docs.forEach((d) => {
      const data = d.data();
      const sid = typeof data.serviceId === 'string' ? data.serviceId : d.id;
      if (sid && /^[a-zA-Z0-9_-]{1,128}$/.test(sid)) {
        aiSessions[sid] = Boolean(data.signedIn);
      }
    });
  } catch (err) {
    handleFirestoreError(err, OperationType.LIST, aiPath);
  }

  return { settings, downloads, webApps, customAis, aiSessions };
}

export async function upsertDownloadRecord(uid: string, item: DownloadItem): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(item.id);
  const path = `users/${uid}/downloads/${docId}`;
  const ref = doc(db, 'users', uid, 'downloads', docId);
  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const patch: Record<string, unknown> = {
        fileName: item.fileName.slice(0, 255) || 'download',
        mimeType: (item.mimeType || 'application/octet-stream').slice(0, 128),
        fileType: item.fileType,
        quality: safeQuality(item.quality),
        status: item.status,
        updatedAt: serverTimestamp(),
      };
      if (typeof item.totalBytes === 'number' && item.totalBytes >= 0) {
        patch.totalBytes = item.totalBytes;
      }
      await updateDoc(ref, patch);
    } else {
      const payload: Record<string, unknown> = {
        ownerId: uid,
        url: item.url.slice(0, 2048),
        fileName: item.fileName.slice(0, 255) || 'download',
        mimeType: (item.mimeType || 'application/octet-stream').slice(0, 128),
        fileType: item.fileType,
        quality: safeQuality(item.quality),
        status: item.status,
        folder: item.folder.slice(0, 120) || 'Downloads/MyHelper',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (typeof item.totalBytes === 'number' && item.totalBytes >= 0) {
        payload.totalBytes = item.totalBytes;
      }
      await setDoc(ref, payload);
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
  }
}

export async function removeDownloadRecord(uid: string, id: string): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(id);
  const path = `users/${uid}/downloads/${docId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'downloads', docId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
  }
}

export async function upsertWebAppRecord(uid: string, item: WebAppItem): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(item.id);
  const path = `users/${uid}/webapps/${docId}`;
  const ref = doc(db, 'users', uid, 'webapps', docId);
  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const patch: Record<string, unknown> = {
        name: item.name.slice(0, 80),
        url: item.url.slice(0, 2048),
        color: item.color.slice(0, 16),
        updatedAt: serverTimestamp(),
      };
      if (item.iconUrl) patch.iconUrl = item.iconUrl.slice(0, 2048);
      await updateDoc(ref, patch);
    } else {
      const payload: Record<string, unknown> = {
        ownerId: uid,
        name: item.name.slice(0, 80),
        url: item.url.slice(0, 2048),
        color: item.color.slice(0, 16),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (item.iconUrl) payload.iconUrl = item.iconUrl.slice(0, 2048);
      await setDoc(ref, payload);
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
  }
}

export async function removeWebAppRecord(uid: string, id: string): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(id);
  const path = `users/${uid}/webapps/${docId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'webapps', docId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
  }
}

export async function setAiHubSessionState(
  uid: string,
  serviceId: AiServiceId,
  signedIn: boolean
): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(serviceId);
  const path = `users/${uid}/aihub/${docId}`;
  const ref = doc(db, 'users', uid, 'aihub', docId);
  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      await updateDoc(ref, { signedIn, updatedAt: serverTimestamp() });
    } else {
      await setDoc(ref, {
        ownerId: uid,
        serviceId: docId,
        signedIn,
        updatedAt: serverTimestamp(),
      });
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
  }
}

export async function upsertCustomAiRecord(
  uid: string,
  item: AiServiceDefinition
): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(item.id);
  const path = `users/${uid}/custom_ai/${docId}`;
  const ref = doc(db, 'users', uid, 'custom_ai', docId);
  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const patch: Record<string, unknown> = {
        name: item.name.slice(0, 80),
        url: item.url.slice(0, 2048),
        accentHex: item.accentHex.slice(0, 16),
        updatedAt: serverTimestamp(),
      };
      if (item.iconUrl) patch.iconUrl = item.iconUrl.slice(0, 2048);
      await updateDoc(ref, patch);
    } else {
      const payload: Record<string, unknown> = {
        ownerId: uid,
        name: item.name.slice(0, 80),
        url: item.url.slice(0, 2048),
        accentHex: item.accentHex.slice(0, 16),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (item.iconUrl) payload.iconUrl = item.iconUrl.slice(0, 2048);
      await setDoc(ref, payload);
    }
  } catch (err) {
    handleFirestoreError(err, OperationType.WRITE, path);
  }
}

export async function removeCustomAiRecord(uid: string, id: string): Promise<void> {
  if (!auth.currentUser || auth.currentUser.uid !== uid) return;
  const docId = safeId(id);
  const path = `users/${uid}/custom_ai/${docId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'custom_ai', docId));
  } catch (err) {
    handleFirestoreError(err, OperationType.DELETE, path);
  }
}
