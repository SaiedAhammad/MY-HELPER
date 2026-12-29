export type LanguageCode = 'en' | 'bn';
export type ThemeMode = 'system' | 'light' | 'dark';
export type TabId = 'home' | 'downloads' | 'aihub' | 'notebook' | 'myapps' | 'vpn' | 'settings';
export type DownloadType = 'image' | 'media' | 'document' | 'other';
export type DownloadQuality = 'best' | '8k' | '4k' | '1080p' | '720p' | '480p' | 'audio' | 'thumbnail';
export type AiServiceId = string;

export type DownloadStatus =
  | 'queued'
  | 'downloading'
  | 'paused'
  | 'completed'
  | 'failed'
  | 'cancelled';

export interface DownloadItem {
  id: string;
  url: string;
  fileName: string;
  mimeType: string;
  fileType: DownloadType;
  quality: DownloadQuality;
  totalBytes: number | null;
  receivedBytes: number;
  speedBps: number;
  acceptsRanges: boolean;
  status: DownloadStatus;
  errorMessage?: string;
  folder: string;
  createdAt: number;
  completedAt?: number;
  hasBlob: boolean;
  isImageThumb?: boolean;
}

export interface WebAppItem {
  id: string;
  name: string;
  url: string;
  color: string;
  iconUrl?: string;
  createdAt: number;
  updatedAt: number;
}

export type NoteColorId =
  | 'default'
  | 'coral'
  | 'peach'
  | 'sand'
  | 'mint'
  | 'sage'
  | 'fog'
  | 'storm'
  | 'dusk'
  | 'blossom'
  | 'clay';

export interface NoteChecklistItem {
  id: string;
  text: string;
  checked: boolean;
}

export interface NotebookNote {
  id: string;
  title: string;
  content: string;
  isChecklist: boolean;
  items: NoteChecklistItem[];
  color: NoteColorId;
  pinned: boolean;
  archived: boolean;
  labels: string[];
  createdAt: number;
  updatedAt: number;
}

export interface AiServiceDefinition {
  id: AiServiceId;
  name: string;
  url: string;
  logoutUrl: string;
  domain: string;
  accentHex: string;
  iconUrl?: string;
  isCustom?: boolean;
}

export const AI_HUB_SERVICES: AiServiceDefinition[] = [
  {
    id: 'chatgpt',
    name: 'ChatGPT',
    url: 'https://chatgpt.com',
    logoutUrl: 'https://chatgpt.com/auth/logout',
    domain: 'chatgpt.com',
    accentHex: '#10A37F',
  },
  {
    id: 'claude',
    name: 'Claude',
    url: 'https://claude.ai',
    logoutUrl: 'https://claude.ai/logout',
    domain: 'claude.ai',
    accentHex: '#D97757',
  },
  {
    id: 'perplexity',
    name: 'Perplexity',
    url: 'https://www.perplexity.ai',
    logoutUrl: 'https://www.perplexity.ai/settings/account',
    domain: 'perplexity.ai',
    accentHex: '#20B8CD',
  },
  {
    id: 'gemini',
    name: 'Gemini',
    url: 'https://gemini.google.com',
    logoutUrl: 'https://accounts.google.com/Logout',
    domain: 'gemini.google.com',
    accentHex: '#4E8BFF',
  },
  {
    id: 'notebooklm',
    name: 'NotebookLM',
    url: 'https://notebooklm.google.com',
    logoutUrl: 'https://accounts.google.com/Logout',
    domain: 'notebooklm.google.com',
    accentHex: '#1B8A8F',
  },
];

export interface AppSettings {
  language: LanguageCode;
  themeMode: ThemeMode;
  downloadFolder: string;
  wifiOnly: boolean;
  maxSimultaneous: 1 | 2 | 3;
  notificationsEnabled: boolean;
  defaultQuality: DownloadQuality;
}

export const DEFAULT_SETTINGS: AppSettings = {
  language: 'en',
  themeMode: 'system',
  downloadFolder: 'Downloads/MyHelper',
  wifiOnly: false,
  maxSimultaneous: 2,
  notificationsEnabled: false,
  defaultQuality: 'best',
};

export const QUALITY_OPTIONS: Array<{ id: DownloadQuality; maxWidth: number | null }> = [
  { id: 'best', maxWidth: null },
  { id: '8k', maxWidth: 7680 },
  { id: '4k', maxWidth: 3840 },
  { id: '1080p', maxWidth: 1920 },
  { id: '720p', maxWidth: 1280 },
  { id: '480p', maxWidth: 854 },
  { id: 'audio', maxWidth: null },
];

export const ROBOT_ICON_PATH = '/src/assets/images/my_helper_icon_hd_1798397656981.jpg';
export const ROBOT_WORKING_ICON_PATH = '/src/assets/images/robot_working_hd_1798397891070.jpg';
