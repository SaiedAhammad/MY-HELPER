import express from 'express';
import dns from 'node:dns/promises';
import net from 'node:net';
import path from 'node:path';
import fs from 'node:fs';
import { Readable } from 'node:stream';
import JSZip from 'jszip';
import { createServer as createViteServer } from 'vite';

const PORT = Number(process.env.PORT || 3000);
const MAX_REDIRECTS = 5;
const REQUEST_TIMEOUT_MS = 30_000;
const RANGE_REGEX = /^bytes=\d+-\d*$/;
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

function isUnsupportedVideoPageUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl.trim());
    const host = parsed.hostname.toLowerCase().replace(/^www\./, '');
    const lastSeg = parsed.pathname.split('/').filter(Boolean).pop() || '';
    const ext = lastSeg.includes('.') ? lastSeg.split('.').pop()!.toLowerCase() : '';
    if (ext && DIRECT_MEDIA_EXTENSIONS.has(ext)) return false;
    return UNSUPPORTED_VIDEO_HOSTS.some((blocked) => host === blocked || host.endsWith(`.${blocked}`));
  } catch {
    return false;
  }
}

function isHtmlContentType(contentType: string): boolean {
  const mime = contentType.split(';')[0].trim().toLowerCase();
  return mime === 'text/html' || mime === 'application/xhtml+xml';
}

function isPrivateIpv4(ip: string): boolean {
  const parts = ip.split('.').map(Number);
  if (parts.length !== 4 || parts.some((n) => Number.isNaN(n) || n < 0 || n > 255)) {
    return true;
  }
  const [a, b] = parts;
  if (a === 0 || a === 10 || a === 127) return true;
  if (a === 169 && b === 254) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 192 && b === 168) return true;
  if (a === 100 && b >= 64 && b <= 127) return true;
  if (a >= 224) return true;
  return false;
}

function isPrivateIpv6(ip: string): boolean {
  const lower = ip.toLowerCase();
  if (lower === '::' || lower === '::1') return true;
  if (lower.startsWith('fc') || lower.startsWith('fd')) return true;
  if (lower.startsWith('fe8') || lower.startsWith('fe9') || lower.startsWith('fea') || lower.startsWith('feb')) {
    return true;
  }
  if (lower.startsWith('ff')) return true;
  if (lower.startsWith('::ffff:')) {
    const mapped = lower.slice(7);
    if (net.isIPv4(mapped)) return isPrivateIpv4(mapped);
  }
  return false;
}

async function assertSafeUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error('Invalid URL format.');
  }

  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Only http:// and https:// links are allowed.');
  }

  const host = parsed.hostname.toLowerCase().replace(/^\[|\]$/g, '');
  if (!host || host === 'localhost' || host.endsWith('.local') || host.endsWith('.internal')) {
    throw new Error('Local or private network addresses are not allowed.');
  }

  const ipVersion = net.isIP(host);
  if (ipVersion === 4 && isPrivateIpv4(host)) {
    throw new Error('Private IP addresses are not allowed.');
  }
  if (ipVersion === 6 && isPrivateIpv6(host)) {
    throw new Error('Private IP addresses are not allowed.');
  }

  if (ipVersion === 0) {
    const records = await dns.lookup(host, { all: true });
    if (!records.length) {
      throw new Error('Could not resolve hostname.');
    }
    for (const rec of records) {
      if (rec.family === 4 && isPrivateIpv4(rec.address)) {
        throw new Error('Resolved to a private IP address.');
      }
      if (rec.family === 6 && isPrivateIpv6(rec.address)) {
        throw new Error('Resolved to a private IP address.');
      }
    }
  }

  return parsed;
}

function parseFilename(contentDisposition: string | null, resolvedUrl: string, contentType: string): string {
  if (contentDisposition) {
    const utfMatch = contentDisposition.match(/filename\*\s*=\s*(?:UTF-8'')?([^;\n]+)/i);
    if (utfMatch?.[1]) {
      try {
        const cleaned = decodeURIComponent(utfMatch[1].trim().replace(/^["']|["']$/g, ''));
        const base = path.basename(cleaned).replace(/[<>:"/\\|?*\x00-\x1F]/g, '_').trim();
        if (base) return base;
      } catch {
        // Fallback below
      }
    }
    const asciiMatch = contentDisposition.match(/filename\s*=\s*("?)([^";\n]+)\1/i);
    if (asciiMatch?.[2]) {
      const base = path.basename(asciiMatch[2].trim()).replace(/[<>:"/\\|?*\x00-\x1F]/g, '_').trim();
      if (base) return base;
    }
  }

  try {
    const urlObj = new URL(resolvedUrl);
    const seg = decodeURIComponent(path.basename(urlObj.pathname));
    const clean = seg.replace(/[<>:"/\\|?*\x00-\x1F]/g, '_').trim();
    if (clean && clean !== '/' && clean !== '.') {
      if (clean.includes('.')) return clean;
      const ext = mimeToExtension(contentType);
      return ext ? `${clean}.${ext}` : clean;
    }
  } catch {
    // Fallback below
  }

  const ext = mimeToExtension(contentType);
  return ext ? `download_${Date.now()}.${ext}` : `download_${Date.now()}`;
}

function mimeToExtension(contentType: string): string {
  const mime = contentType.split(';')[0].trim().toLowerCase();
  const map: Record<string, string> = {
    'image/jpeg': 'jpg',
    'image/png': 'png',
    'image/webp': 'webp',
    'image/gif': 'gif',
    'image/svg+xml': 'svg',
    'application/pdf': 'pdf',
    'application/zip': 'zip',
    'application/json': 'json',
    'text/plain': 'txt',
    'text/csv': 'csv',
    'video/mp4': 'mp4',
    'video/webm': 'webm',
    'audio/mpeg': 'mp3',
    'audio/ogg': 'ogg',
    'audio/wav': 'wav',
    'audio/mp4': 'm4a',
    'application/vnd.android.package-archive': 'apk',
  };
  return map[mime] || '';
}

async function fetchWithSafeRedirects(
  initialUrl: string,
  method: 'GET' | 'HEAD',
  headers: Record<string, string>,
  signal: AbortSignal
): Promise<{ response: Response; finalUrl: string }> {
  let currentUrl = initialUrl;

  for (let hop = 0; hop <= MAX_REDIRECTS; hop++) {
    const safeUrl = await assertSafeUrl(currentUrl);
    const response = await fetch(safeUrl.toString(), {
      method,
      headers,
      redirect: 'manual',
      signal,
    });

    if (response.status >= 300 && response.status < 400) {
      const location = response.headers.get('location');
      if (!location) {
        return { response, finalUrl: safeUrl.toString() };
      }
      if (hop === MAX_REDIRECTS) {
        throw new Error('Too many redirects.');
      }
      currentUrl = new URL(location, safeUrl).toString();
      continue;
    }

    return { response, finalUrl: safeUrl.toString() };
  }

  throw new Error('Too many redirects.');
}

async function addDirectoryToZip(zip: JSZip, dirPath: string, zipFolder: string) {
  const entries = await fs.promises.readdir(dirPath, { withFileTypes: true });
  for (const entry of entries) {
    const fullPath = path.join(dirPath, entry.name);
    const relPath = zipFolder ? `${zipFolder}/${entry.name}` : entry.name;
    if (entry.isDirectory()) {
      await addDirectoryToZip(zip, fullPath, relPath);
    } else if (entry.isFile()) {
      const data = await fs.promises.readFile(fullPath);
      zip.file(relPath, data);
    }
  }
}

async function startServer() {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);

  app.get('/api/health', (_req, res) => {
    res.json({ ok: true });
  });

  app.get('/api/vpn-servers', async (_req, res) => {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 15_000);
    try {
      const response = await fetch('https://www.vpngate.net/api/iphone/', {
        headers: { 'User-Agent': 'MyHelper/1.0' },
        signal: controller.signal,
      });
      if (!response.ok) {
        res.status(502).json({ error: `VPNGate responded with ${response.status}` });
        return;
      }
      const csv = await response.text();
      const lines = csv.split(/\r?\n/).filter((l) => l && !l.startsWith('*') && !l.startsWith('#'));
      const candidates: Array<{
        id: string;
        name: string;
        countryName: string;
        countryCode: string;
        ip: string;
        pingMs: number;
        speedMbps: number;
        sessions: number;
        ovpnConfig: string;
      }> = [];

      for (const line of lines) {
        const parts = line.split(',');
        if (parts.length < 15) continue;
        const hostName = parts[0].trim();
        const ip = parts[1].trim();
        const pingMs = Number.parseInt(parts[3].trim(), 10) || 999;
        const speedBps = Number.parseInt(parts[4].trim(), 10) || 0;
        const countryName = parts[5].trim() || 'Global';
        const countryCode = (parts[6].trim() || 'UN').toUpperCase();
        const sessions = Number.parseInt(parts[7].trim(), 10) || 0;
        const b64 = parts[14].trim();
        if (!ip || b64.length < 100) continue;

        let ovpn = '';
        try {
          ovpn = Buffer.from(b64, 'base64').toString('utf8');
        } catch {
          continue;
        }
        if (!ovpn.includes('remote ') || !ovpn.includes('<ca>')) continue;
        if (/^\s*auth-user-pass\b/im.test(ovpn)) continue;

        candidates.push({
          id: `vg_${ip}_${countryCode}`,
          name: `${countryName} · ${hostName}`,
          countryName,
          countryCode,
          ip,
          pingMs: Math.min(Math.max(pingMs, 1), 999),
          speedMbps: Math.max(1, Math.round(speedBps / 1_000_000)),
          sessions,
          ovpnConfig: ovpn,
        });
      }

      candidates.sort((a, b) => (b.speedMbps * 10 - b.pingMs) - (a.speedMbps * 10 - a.pingMs));
      const picked = new Map<string, (typeof candidates)[number]>();
      for (const s of candidates) {
        if (picked.size >= 20) break;
        if (![...picked.values()].some((x) => x.countryCode === s.countryCode)) {
          picked.set(s.id, s);
        }
      }
      for (const s of candidates) {
        if (picked.size >= 20) break;
        if (!picked.has(s.id)) picked.set(s.id, s);
      }

      res.json({ servers: [...picked.values()] });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to fetch public VPN servers.';
      res.status(502).json({ error: msg });
    } finally {
      clearTimeout(timeout);
    }
  });

  app.get('/api/video-info', async (req, res) => {
    const rawUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url parameter.' });
      return;
    }
    try {
      const parsed = await assertSafeUrl(rawUrl);
      const host = parsed.hostname.toLowerCase().replace(/^www\./, '');
      const sourcePlatform = host.includes('youtube.') || host === 'youtu.be'
        ? 'YouTube'
        : host.includes('facebook.') || host.includes('fb.watch') || host === 'fb.com'
          ? 'Facebook'
          : host.includes('instagram.')
            ? 'Instagram'
            : host.includes('tiktok.')
              ? 'TikTok'
              : host === 'twitter.com' || host === 'x.com'
                ? 'X / Twitter'
                : host.includes('vimeo.')
                  ? 'Vimeo'
                  : host;

      if (sourcePlatform === 'YouTube') {
        const oembed = await fetch(
          `https://www.youtube.com/oembed?url=${encodeURIComponent(rawUrl)}&format=json`,
          { signal: AbortSignal.timeout(8000) }
        );
        if (oembed.ok) {
          const data = (await oembed.json()) as { title?: string; thumbnail_url?: string };
          const idMatch = rawUrl.match(/(?:v=|youtu\.be\/|shorts\/)([A-Za-z0-9_-]{11})/);
          const thumb = idMatch?.[1]
            ? `https://i.ytimg.com/vi/${idMatch[1]}/maxresdefault.jpg`
            : data.thumbnail_url || '';
          res.json({
            url: rawUrl,
            title: data.title || 'YouTube Video',
            sourcePlatform: 'YouTube',
            thumbnailUrl: thumb,
            fallbackThumbnailUrl: data.thumbnail_url || '',
          });
          return;
        }
      }

      res.json({
        url: rawUrl,
        title: parsed.pathname.split('/').filter(Boolean).pop() || sourcePlatform,
        sourcePlatform,
        thumbnailUrl: '',
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to inspect link.';
      res.status(400).json({ error: msg });
    }
  });

  app.get('/api/vpn-servers', async (_req, res) => {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 15_000);
    try {
      const response = await fetch('https://www.vpngate.net/api/iphone/', {
        headers: { 'User-Agent': 'MyHelper/1.0' },
        signal: controller.signal,
      });
      if (!response.ok) {
        res.status(502).json({ error: `VPNGate responded with ${response.status}` });
        return;
      }
      const csv = await response.text();
      const lines = csv.split(/\r?\n/).filter((l) => l && !l.startsWith('*') && !l.startsWith('#'));
      const candidates: Array<{
        id: string;
        name: string;
        countryName: string;
        countryCode: string;
        ip: string;
        pingMs: number;
        speedMbps: number;
        sessions: number;
        ovpnConfig: string;
      }> = [];

      for (const line of lines) {
        const parts = line.split(',');
        if (parts.length < 15) continue;
        const hostName = parts[0].trim();
        const ip = parts[1].trim();
        const pingMs = Number.parseInt(parts[3].trim(), 10) || 999;
        const speedBps = Number.parseInt(parts[4].trim(), 10) || 0;
        const countryName = parts[5].trim() || 'Global';
        const countryCode = (parts[6].trim() || 'UN').toUpperCase();
        const sessions = Number.parseInt(parts[7].trim(), 10) || 0;
        const b64 = parts[14].trim();
        if (!ip || b64.length < 100) continue;

        let ovpn = '';
        try {
          ovpn = Buffer.from(b64, 'base64').toString('utf8');
        } catch {
          continue;
        }
        if (!ovpn.includes('remote ') || !ovpn.includes('<ca>')) continue;
        if (/^\s*auth-user-pass\b/im.test(ovpn)) continue;

        candidates.push({
          id: `vg_${ip}_${countryCode}`,
          name: `${countryName} · ${hostName}`,
          countryName,
          countryCode,
          ip,
          pingMs: Math.min(Math.max(pingMs, 1), 999),
          speedMbps: Math.max(1, Math.round(speedBps / 1_000_000)),
          sessions,
          ovpnConfig: ovpn,
        });
      }

      candidates.sort((a, b) => (b.speedMbps * 10 - b.pingMs) - (a.speedMbps * 10 - a.pingMs));
      const picked = new Map<string, (typeof candidates)[number]>();
      for (const s of candidates) {
        if (picked.size >= 20) break;
        if (![...picked.values()].some((x) => x.countryCode === s.countryCode)) {
          picked.set(s.id, s);
        }
      }
      for (const s of candidates) {
        if (picked.size >= 20) break;
        if (!picked.has(s.id)) picked.set(s.id, s);
      }

      res.json({ servers: [...picked.values()] });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to fetch public VPN servers.';
      res.status(502).json({ error: msg });
    } finally {
      clearTimeout(timeout);
    }
  });

  app.get('/api/video-info', async (req, res) => {
    const rawUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url parameter.' });
      return;
    }
    try {
      const parsed = await assertSafeUrl(rawUrl);
      const host = parsed.hostname.toLowerCase().replace(/^www\./, '');
      const sourcePlatform = host.includes('youtube.') || host === 'youtu.be'
        ? 'YouTube'
        : host.includes('facebook.') || host.includes('fb.watch') || host === 'fb.com'
          ? 'Facebook'
          : host.includes('instagram.')
            ? 'Instagram'
            : host.includes('tiktok.')
              ? 'TikTok'
              : host === 'twitter.com' || host === 'x.com'
                ? 'X / Twitter'
                : host.includes('vimeo.')
                  ? 'Vimeo'
                  : host;

      if (sourcePlatform === 'YouTube') {
        const oembed = await fetch(
          `https://www.youtube.com/oembed?url=${encodeURIComponent(rawUrl)}&format=json`,
          { signal: AbortSignal.timeout(8000) }
        );
        if (oembed.ok) {
          const data = (await oembed.json()) as { title?: string; thumbnail_url?: string };
          const idMatch = rawUrl.match(/(?:v=|youtu\.be\/|shorts\/)([A-Za-z0-9_-]{11})/);
          const thumb = idMatch?.[1]
            ? `https://i.ytimg.com/vi/${idMatch[1]}/maxresdefault.jpg`
            : data.thumbnail_url || '';
          res.json({
            url: rawUrl,
            title: data.title || 'YouTube Video',
            sourcePlatform: 'YouTube',
            thumbnailUrl: thumb,
            fallbackThumbnailUrl: data.thumbnail_url || '',
          });
          return;
        }
      }

      res.json({
        url: rawUrl,
        title: parsed.pathname.split('/').filter(Boolean).pop() || sourcePlatform,
        sourcePlatform,
        thumbnailUrl: '',
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to inspect link.';
      res.status(400).json({ error: msg });
    }
  });

  app.get('/api/download-meta', async (req, res) => {
    const targetUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
    if (!targetUrl) {
      res.status(400).json({ error: 'Missing url parameter.' });
      return;
    }
    if (isUnsupportedVideoPageUrl(targetUrl)) {
      res.status(422).json({
        error: 'YouTube, Facebook, Instagram, and TikTok links are protected webpages, not direct video files.',
      });
      return;
    }

    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 15_000);

    try {
      const headers = { 'User-Agent': 'MyHelper/1.0 (Personal Downloader)' };
      let result = await fetchWithSafeRedirects(targetUrl, 'HEAD', headers, controller.signal);

      if (result.response.status === 405 || result.response.status === 403 || result.response.status === 501) {
        result = await fetchWithSafeRedirects(
          targetUrl,
          'GET',
          { ...headers, Range: 'bytes=0-0' },
          controller.signal
        );
        result.response.body?.cancel().catch(() => undefined);
      }

      if (!result.response.ok && result.response.status !== 206) {
        res.status(502).json({ error: `Remote server responded with ${result.response.status}.` });
        return;
      }

      const contentType = result.response.headers.get('content-type') || 'application/octet-stream';
      if (isUnsupportedVideoPageUrl(result.finalUrl) || isHtmlContentType(contentType)) {
        res.status(422).json({
          error: 'This link returned a webpage (HTML), not a direct file or media download.',
        });
        return;
      }
      const contentLengthHeader = result.response.headers.get('content-length');
      const contentRangeHeader = result.response.headers.get('content-range');
      let totalBytes: number | null = null;

      if (contentRangeHeader) {
        const match = contentRangeHeader.match(/\/(\d+)$/);
        if (match?.[1]) totalBytes = Number(match[1]);
      } else if (contentLengthHeader && /^\d+$/.test(contentLengthHeader)) {
        totalBytes = Number(contentLengthHeader);
      }

      const acceptRanges =
        (result.response.headers.get('accept-ranges') || '').toLowerCase() === 'bytes' ||
        result.response.status === 206;

      const fileName = parseFilename(
        result.response.headers.get('content-disposition'),
        result.finalUrl,
        contentType
      );

      res.json({
        finalUrl: result.finalUrl,
        fileName,
        contentType: contentType.split(';')[0].trim(),
        totalBytes,
        acceptsRanges: acceptRanges,
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to inspect link.';
      res.status(400).json({ error: message });
    } finally {
      clearTimeout(timeout);
    }
  });

  app.get('/api/download-proxy', async (req, res) => {
    const targetUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
    if (!targetUrl) {
      res.status(400).json({ error: 'Missing url parameter.' });
      return;
    }
    if (isUnsupportedVideoPageUrl(targetUrl)) {
      res.status(422).json({
        error: 'YouTube, Facebook, Instagram, and TikTok links are protected webpages, not direct video files.',
      });
      return;
    }

    const upstreamController = new AbortController();
    const timeout = setTimeout(() => upstreamController.abort(), REQUEST_TIMEOUT_MS);

    req.on('close', () => {
      if (!res.writableEnded) {
        upstreamController.abort();
      }
    });

    const reqHeaders: Record<string, string> = {
      'User-Agent': 'MyHelper/1.0 (Personal Downloader)',
      Accept: '*/*',
    };

    const incomingRange = typeof req.headers.range === 'string' ? req.headers.range.trim() : '';
    if (incomingRange && RANGE_REGEX.test(incomingRange)) {
      reqHeaders.Range = incomingRange;
    }

    try {
      const { response, finalUrl } = await fetchWithSafeRedirects(
        targetUrl,
        'GET',
        reqHeaders,
        upstreamController.signal
      );
      clearTimeout(timeout);

      if (!response.ok && response.status !== 206) {
        res.status(response.status === 416 ? 416 : 502).json({
          error: `Remote server responded with status ${response.status}.`,
        });
        return;
      }

      const contentType = response.headers.get('content-type') || 'application/octet-stream';
      if (isUnsupportedVideoPageUrl(finalUrl) || isHtmlContentType(contentType)) {
        response.body?.cancel().catch(() => undefined);
        res.status(422).json({
          error: 'This link returned a webpage (HTML), not a direct file or media download.',
        });
        return;
      }
      const contentDisposition = response.headers.get('content-disposition');
      const contentLength = response.headers.get('content-length');
      const contentRange = response.headers.get('content-range');
      const acceptRanges =
        (response.headers.get('accept-ranges') || '').toLowerCase() === 'bytes' ||
        response.status === 206;

      const fileName = parseFilename(contentDisposition, finalUrl, contentType);

      res.status(response.status);
      res.setHeader('Content-Type', contentType);
      res.setHeader('Cache-Control', 'no-store');
      res.setHeader('X-Content-Type-Options', 'nosniff');
      res.setHeader('X-Resolved-Filename', encodeURIComponent(fileName));
      res.setHeader('X-Resolved-Url', encodeURIComponent(finalUrl));
      res.setHeader('X-Accept-Ranges', acceptRanges ? 'bytes' : 'none');

      if (contentLength) {
        res.setHeader('Content-Length', contentLength);
      }
      if (contentRange) {
        res.setHeader('Content-Range', contentRange);
      }
      if (acceptRanges) {
        res.setHeader('Accept-Ranges', 'bytes');
      }

      res.setHeader(
        'Access-Control-Expose-Headers',
        'Content-Length, Content-Range, Accept-Ranges, X-Resolved-Filename, X-Resolved-Url, X-Accept-Ranges'
      );

      if (!response.body) {
        res.end();
        return;
      }

      const nodeStream = Readable.fromWeb(response.body as unknown as import('node:stream/web').ReadableStream);
      nodeStream.on('error', () => {
        if (!res.headersSent) {
          res.status(502).end('Stream error');
        } else {
          res.destroy();
        }
      });
      nodeStream.pipe(res);
    } catch (err) {
      clearTimeout(timeout);
      if (upstreamController.signal.aborted) {
        if (!res.headersSent) res.status(499).end();
        return;
      }
      const message = err instanceof Error ? err.message : 'Download failed.';
      if (!res.headersSent) {
        res.status(400).json({ error: message });
      }
    }
  });

  app.get('/api/site-icon', async (req, res) => {
    const targetUrl = typeof req.query.url === 'string' ? req.query.url.trim() : '';
    if (!targetUrl) {
      res.status(400).json({ error: 'Missing url parameter.' });
      return;
    }

    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 10_000);

    try {
      const { response, finalUrl } = await fetchWithSafeRedirects(
        targetUrl,
        'GET',
        {
          'User-Agent':
            'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
          Accept: 'text/html,application/xhtml+xml;q=0.9,*/*;q=0.8',
        },
        controller.signal
      );

      if (!response.ok) {
        const originIcon = new URL('/favicon.ico', finalUrl).toString();
        res.json({ iconUrl: originIcon, source: 'fallback' });
        return;
      }

      const html = (await response.text()).slice(0, 120_000);
      const candidates: Array<{ url: string; score: number }> = [];

      const linkTags = html.match(/<link\b[^>]*>/gi) || [];
      for (const tag of linkTags) {
        const relMatch = tag.match(/rel\s*=\s*["']([^"']+)["']/i);
        const hrefMatch = tag.match(/href\s*=\s*["']([^"']+)["']/i);
        if (!relMatch || !hrefMatch) continue;
        const rel = relMatch[1].toLowerCase();
        const href = hrefMatch[1].trim();
        if (!href || href.startsWith('data:')) continue;

        let score = 0;
        if (rel.includes('apple-touch-icon')) score = 100;
        else if (rel.includes('icon')) score = 70;
        else if (rel.includes('shortcut')) score = 50;
        else continue;

        const sizesMatch = tag.match(/sizes\s*=\s*["'](\d+)x(\d+)["']/i);
        if (sizesMatch) {
          score += Math.min(Number(sizesMatch[1]) || 0, 512) / 10;
        }
        if (/\.svg(\?|$)/i.test(href)) score += 25;
        if (/\.png(\?|$)/i.test(href)) score += 10;

        try {
          candidates.push({ url: new URL(href, finalUrl).toString(), score });
        } catch {
          // Skip invalid href
        }
      }

      const ogMatch = html.match(
        /<meta\b[^>]*property\s*=\s*["']og:image["'][^>]*content\s*=\s*["']([^"']+)["'][^>]*>/i
      );
      if (ogMatch?.[1]) {
        try {
          candidates.push({ url: new URL(ogMatch[1].trim(), finalUrl).toString(), score: 40 });
        } catch {
          // Skip
        }
      }

      candidates.sort((a, b) => b.score - a.score);
      const bestUrl = candidates[0]?.url || new URL('/favicon.ico', finalUrl).toString();
      res.json({ iconUrl: bestUrl, source: candidates.length > 0 ? 'html' : 'fallback' });
    } catch {
      try {
        const parsed = await assertSafeUrl(targetUrl);
        res.json({ iconUrl: new URL('/favicon.ico', parsed).toString(), source: 'fallback' });
      } catch {
        res.status(400).json({ error: 'Invalid URL.' });
      }
    } finally {
      clearTimeout(timeout);
    }
  });

  app.get('/api/android-project.zip', async (_req, res) => {
    const projectDir = path.resolve(process.cwd(), 'android-project');
    if (!fs.existsSync(projectDir)) {
      res.status(404).json({ error: 'Android project source folder not found.' });
      return;
    }

    try {
      const zip = new JSZip();
      await addDirectoryToZip(zip, projectDir, 'MyHelper');

      // Include the HD standing & working sitting robot icons directly inside drawable-nodpi
      const robotImg = path.resolve(
        process.cwd(),
        'src/assets/images/my_helper_icon_hd_1798397656981.jpg'
      );
      if (fs.existsSync(robotImg)) {
        const imgBuf = await fs.promises.readFile(robotImg);
        zip.file('MyHelper/app/src/main/res/drawable-nodpi/robot_helper.jpg', imgBuf);
      }
      const robotWorkingImg = path.resolve(
        process.cwd(),
        'src/assets/images/robot_working_hd_1798397891070.jpg'
      );
      if (fs.existsSync(robotWorkingImg)) {
        const workBuf = await fs.promises.readFile(robotWorkingImg);
        zip.file('MyHelper/app/src/main/res/drawable-nodpi/robot_helper_working.jpg', workBuf);
      }

      const buffer = await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="MyHelper-Phase1-Android.zip"');
      res.setHeader('Content-Length', String(buffer.length));
      res.setHeader('Cache-Control', 'no-store');
      res.send(buffer);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Failed to build zip archive.';
      res.status(500).json({ error: message });
    }
  });

  const isProd = process.env.NODE_ENV === 'production';
  if (!isProd) {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`My Helper server listening on http://localhost:${PORT}`);
  });
}

startServer();
