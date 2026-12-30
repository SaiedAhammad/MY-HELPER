// Encrypted local IndexedDB storage for Private Locker / Vault and Voice Recordings.
// Nothing leaves the device or gets uploaded to cloud storage.

export interface VaultItemMeta {
  id: string;
  name: string;
  mimeType: string;
  size: number;
  category: string;
  addedAt: number;
  ivHex: string; // AES-GCM 96-bit IV used to encrypt the blob
}

export interface VaultConfig {
  saltHex: string;
  verifierHex: string;
  customCategories: string[];
}

export interface RecordingMeta {
  id: string;
  name: string;
  mimeType: string;
  durationSec: number;
  size: number;
  createdAt: number;
}

const DB_NAME = 'myhelper_local_tools_v1';
const DB_VERSION = 1;
const STORE_VAULT_BLOBS = 'vault_blobs';
const STORE_RECORDING_BLOBS = 'recording_blobs';

const VAULT_CONFIG_KEY = 'myhelper_vault_config_v1';
const VAULT_ITEMS_KEY = 'myhelper_vault_items_v1';
const RECORDINGS_META_KEY = 'myhelper_recordings_meta_v1';

export const BUILT_IN_VAULT_CATEGORIES = [
  { id: 'photos', labelEn: 'Photos', labelBn: 'ছবি' },
  { id: 'videos', labelEn: 'Videos', labelBn: 'ভিডিও' },
  { id: 'audio', labelEn: 'Audio', labelBn: 'অডিও' },
  { id: 'documents', labelEn: 'Documents', labelBn: 'ডকুমেন্ট' },
  { id: 'files', labelEn: 'Other Files', labelBn: 'অন্যান্য ফাইল' },
] as const;

export function guessVaultCategory(mimeType: string, fileName: string): string {
  const m = mimeType.toLowerCase();
  const n = fileName.toLowerCase();
  if (m.startsWith('image/') || /\.(png|jpe?g|webp|gif|bmp|heic|svg)$/.test(n)) return 'photos';
  if (m.startsWith('video/') || /\.(mp4|mkv|mov|webm|avi|3gp)$/.test(n)) return 'videos';
  if (m.startsWith('audio/') || /\.(mp3|m4a|wav|ogg|aac|flac|opus)$/.test(n)) return 'audio';
  if (
    m.includes('pdf') ||
    m.includes('word') ||
    m.includes('excel') ||
    m.includes('sheet') ||
    m.includes('presentation') ||
    m.startsWith('text/') ||
    /\.(pdf|docx?|xlsx?|pptx?|txt|csv|rtf)$/.test(n)
  ) {
    return 'documents';
  }
  return 'files';
}

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function hexToBytes(hex: string): Uint8Array {
  const clean = hex.length % 2 === 0 ? hex : `0${hex}`;
  const out = new Uint8Array(clean.length / 2);
  for (let i = 0; i < out.length; i++) {
    out[i] = parseInt(clean.slice(i * 2, i * 2 + 2), 16);
  }
  return out;
}

function openToolsDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_VAULT_BLOBS)) {
        db.createObjectStore(STORE_VAULT_BLOBS);
      }
      if (!db.objectStoreNames.contains(STORE_RECORDING_BLOBS)) {
        db.createObjectStore(STORE_RECORDING_BLOBS);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

async function idbPut(store: string, key: string, value: Blob | ArrayBuffer): Promise<void> {
  const db = await openToolsDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readwrite');
    tx.objectStore(store).put(value, key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

async function idbGet<T>(store: string, key: string): Promise<T | null> {
  const db = await openToolsDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readonly');
    const req = tx.objectStore(store).get(key);
    req.onsuccess = () => resolve((req.result as T | undefined) ?? null);
    req.onerror = () => reject(req.error);
  });
}

async function idbDelete(store: string, key: string): Promise<void> {
  const db = await openToolsDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, 'readwrite');
    tx.objectStore(store).delete(key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

// --- Vault Crypto (PBKDF2-SHA256 + AES-256-GCM) ---
export async function deriveVaultKey(password: string, saltHex: string): Promise<CryptoKey> {
  const enc = new TextEncoder();
  const baseKey = await crypto.subtle.importKey('raw', enc.encode(password), 'PBKDF2', false, [
    'deriveKey',
  ]);
  return crypto.subtle.deriveKey(
    {
      name: 'PBKDF2',
      salt: hexToBytes(saltHex).slice(),
      iterations: 60000,
      hash: 'SHA-256',
    },
    baseKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt', 'decrypt']
  );
}

async function computePasswordVerifier(password: string, saltHex: string): Promise<string> {
  const enc = new TextEncoder();
  const combined = new Uint8Array(hexToBytes(saltHex).length + enc.encode(password).length);
  combined.set(hexToBytes(saltHex), 0);
  combined.set(enc.encode(password), hexToBytes(saltHex).length);
  const digest = await crypto.subtle.digest('SHA-256', combined);
  return bytesToHex(new Uint8Array(digest));
}

export function loadVaultConfig(): VaultConfig | null {
  try {
    const raw = localStorage.getItem(VAULT_CONFIG_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as VaultConfig;
    if (!parsed.saltHex || !parsed.verifierHex) return null;
    return {
      saltHex: parsed.saltHex,
      verifierHex: parsed.verifierHex,
      customCategories: Array.isArray(parsed.customCategories) ? parsed.customCategories : [],
    };
  } catch {
    return null;
  }
}

export function saveVaultConfig(config: VaultConfig): void {
  localStorage.setItem(VAULT_CONFIG_KEY, JSON.stringify(config));
}

export async function createVaultPassword(password: string): Promise<{ config: VaultConfig; key: CryptoKey }> {
  const salt = new Uint8Array(16);
  crypto.getRandomValues(salt);
  const saltHex = bytesToHex(salt);
  const verifierHex = await computePasswordVerifier(password, saltHex);
  const config: VaultConfig = {
    saltHex,
    verifierHex,
    customCategories: [],
  };
  saveVaultConfig(config);
  const key = await deriveVaultKey(password, saltHex);
  return { config, key };
}

export async function verifyVaultPassword(password: string, config: VaultConfig): Promise<CryptoKey | null> {
  const candidate = await computePasswordVerifier(password, config.saltHex);
  if (candidate !== config.verifierHex) return null;
  return deriveVaultKey(password, config.saltHex);
}

export function loadVaultItems(): VaultItemMeta[] {
  try {
    const raw = localStorage.getItem(VAULT_ITEMS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveVaultItems(items: VaultItemMeta[]): void {
  localStorage.setItem(VAULT_ITEMS_KEY, JSON.stringify(items));
}

export async function storeEncryptedVaultFile(
  id: string,
  plainBytes: ArrayBuffer,
  key: CryptoKey
): Promise<string> {
  const iv = new Uint8Array(12);
  crypto.getRandomValues(iv);
  const cipher = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, plainBytes);
  await idbPut(STORE_VAULT_BLOBS, id, cipher);
  return bytesToHex(iv);
}

export async function readDecryptedVaultFile(
  item: VaultItemMeta,
  key: CryptoKey
): Promise<Blob | null> {
  const cipher = await idbGet<ArrayBuffer>(STORE_VAULT_BLOBS, item.id);
  if (!cipher) return null;
  const iv = hexToBytes(item.ivHex).slice();
  const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv }, key, cipher);
  return new Blob([plain], { type: item.mimeType || 'application/octet-stream' });
}

export async function deleteVaultBlob(id: string): Promise<void> {
  await idbDelete(STORE_VAULT_BLOBS, id);
}

export async function reencryptVaultPassword(
  items: VaultItemMeta[],
  oldKey: CryptoKey,
  newPassword: string,
  existingCustomCategories: string[]
): Promise<{ config: VaultConfig; key: CryptoKey; items: VaultItemMeta[] }> {
  const salt = new Uint8Array(16);
  crypto.getRandomValues(salt);
  const saltHex = bytesToHex(salt);
  const verifierHex = await computePasswordVerifier(newPassword, saltHex);
  const newKey = await deriveVaultKey(newPassword, saltHex);

  const updated: VaultItemMeta[] = [];
  for (const item of items) {
    const cipher = await idbGet<ArrayBuffer>(STORE_VAULT_BLOBS, item.id);
    if (!cipher) {
      updated.push(item);
      continue;
    }
    const plain = await crypto.subtle.decrypt(
      { name: 'AES-GCM', iv: hexToBytes(item.ivHex).slice() },
      oldKey,
      cipher
    );
    const newIvHex = await storeEncryptedVaultFile(item.id, plain, newKey);
    updated.push({ ...item, ivHex: newIvHex });
  }

  const config: VaultConfig = {
    saltHex,
    verifierHex,
    customCategories: existingCustomCategories,
  };
  saveVaultConfig(config);
  saveVaultItems(updated);
  return { config, key: newKey, items: updated };
}

// --- Voice Recordings local storage ---
export function loadRecordingsMeta(): RecordingMeta[] {
  try {
    const raw = localStorage.getItem(RECORDINGS_META_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveRecordingsMeta(items: RecordingMeta[]): void {
  localStorage.setItem(RECORDINGS_META_KEY, JSON.stringify(items));
}

export async function saveRecordingBlob(id: string, blob: Blob): Promise<void> {
  await idbPut(STORE_RECORDING_BLOBS, id, blob);
}

export async function getRecordingBlob(id: string): Promise<Blob | null> {
  return idbGet<Blob>(STORE_RECORDING_BLOBS, id);
}

export async function deleteRecordingBlob(id: string): Promise<void> {
  await idbDelete(STORE_RECORDING_BLOBS, id);
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

export function formatDuration(seconds: number): string {
  const s = Math.max(0, Math.floor(seconds));
  const mins = Math.floor(s / 60);
  const secs = s % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}
