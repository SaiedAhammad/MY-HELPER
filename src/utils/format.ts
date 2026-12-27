import { DownloadType } from '../types/app';

export function formatBytes(bytes: number | null | undefined): string {
  if (bytes === null || bytes === undefined || !Number.isFinite(bytes) || bytes < 0) {
    return '—';
  }
  if (bytes === 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const exp = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const val = bytes / Math.pow(1024, exp);
  return `${val >= 100 || exp === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[exp]}`;
}

export function formatSpeed(bps: number): string {
  if (!Number.isFinite(bps) || bps <= 0) return '0 B/s';
  return `${formatBytes(bps)}/s`;
}

export function classifyFileType(mimeType: string, fileName: string): DownloadType {
  const mime = mimeType.toLowerCase();
  const ext = fileName.split('.').pop()?.toLowerCase() || '';

  if (
    mime.startsWith('image/') ||
    ['jpg', 'jpeg', 'png', 'webp', 'gif', 'bmp', 'svg', 'heic', 'avif'].includes(ext)
  ) {
    return 'image';
  }
  if (
    mime.startsWith('video/') ||
    mime.startsWith('audio/') ||
    ['mp4', 'mkv', 'webm', 'mov', 'avi', 'mp3', 'm4a', 'wav', 'ogg', 'flac'].includes(ext)
  ) {
    return 'media';
  }
  if (
    mime.includes('pdf') ||
    mime.includes('text/') ||
    mime.includes('document') ||
    mime.includes('spreadsheet') ||
    mime.includes('presentation') ||
    ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'csv', 'md', 'json'].includes(ext)
  ) {
    return 'document';
  }
  return 'other';
}

export function isValidHttpUrl(input: string): boolean {
  try {
    const parsed = new URL(input.trim());
    return parsed.protocol === 'http:' || parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

export function normalizeWebAppUrl(input: string): string | null {
  const trimmed = input.trim();
  if (!trimmed) return null;
  const candidate = /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
  if (!isValidHttpUrl(candidate)) return null;
  return candidate;
}

export function getHostLabel(url: string): string {
  try {
    return new URL(url).hostname.replace(/^www\./i, '');
  } catch {
    return url;
  }
}

export function getFaviconUrl(url: string): string | null {
  try {
    const parsed = new URL(url);
    return `${parsed.origin}/favicon.ico`;
  } catch {
    return null;
  }
}

export function extractUrlFromSharedText(raw: string): string | null {
  const match = raw.match(/https?:\/\/[^\s]+/i);
  if (match?.[0] && isValidHttpUrl(match[0])) {
    return match[0];
  }
  return isValidHttpUrl(raw) ? raw.trim() : null;
}

const UNSUPPORTED_VIDEO_HOSTS = [
  'youtube.com',
  'youtu.be',
  'facebook.com',
  'fb.watch',
  'fb.com',
  'instagram.com',
  'tiktok.com',
  'twitter.com',
  'x.com',
  'vimeo.com',
  'dailymotion.com',
  'threads.net',
  'reddit.com',
];

const DIRECT_MEDIA_EXTENSIONS = new Set([
  'mp4', 'webm', 'mkv', 'mov', 'avi', 'mp3', 'm4a', 'wav', 'ogg', 'flac',
  'jpg', 'jpeg', 'png', 'webp', 'gif', 'bmp', 'svg', 'heic', 'avif',
  'pdf', 'zip', 'rar', '7z', 'apk', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'csv',
]);

export function isUnsupportedVideoPageUrl(input: string): boolean {
  try {
    const parsed = new URL(input.trim());
    const host = parsed.hostname.toLowerCase().replace(/^www\./, '');
    const lastSeg = parsed.pathname.split('/').filter(Boolean).pop() || '';
    const ext = lastSeg.includes('.') ? lastSeg.split('.').pop()!.toLowerCase() : '';
    if (ext && DIRECT_MEDIA_EXTENSIONS.has(ext)) return false;
    return UNSUPPORTED_VIDEO_HOSTS.some((blocked) => host === blocked || host.endsWith(`.${blocked}`));
  } catch {
    return false;
  }
}

export function isHtmlContentType(contentType: string | null | undefined): boolean {
  const mime = (contentType || '').split(';')[0].trim().toLowerCase();
  return mime === 'text/html' || mime === 'application/xhtml+xml';
}

export function isOnCellularNetwork(): { blocked: boolean; supported: boolean } {
  const nav = navigator as Navigator & {
    connection?: { type?: string };
  };
  const conn = nav.connection;
  if (!conn || typeof conn.type !== 'string') {
    return { blocked: false, supported: false };
  }
  const type = conn.type.toLowerCase();
  const cellularTypes = new Set(['cellular', 'wimax']);
  return { blocked: cellularTypes.has(type), supported: true };
}
