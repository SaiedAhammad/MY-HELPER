export interface ReleaseUpdateInfo {
  repo: string;
  tagName: string;
  versionName: string;
  releaseName: string;
  releaseNotes: string;
  apkUrl: string;
  releaseHtmlUrl: string;
  isUpdateAvailable: boolean;
}

export const DEFAULT_GITHUB_REPO = 'SaiedAhammad/MY-HELPER';

export function parseGithubRepo(input: string): string | null {
  const cleaned = input
    .trim()
    .replace(/^https?:\/\/(www\.)?github\.com\//i, '')
    .replace(/\.git$/i, '')
    .replace(/^\/+|\/+$/g, '');
  const parts = cleaned.split('/');
  if (parts.length < 2) return null;
  const owner = parts[0];
  const repo = parts[1];
  if (!/^[A-Za-z0-9_.-]+$/.test(owner) || !/^[A-Za-z0-9_.-]+$/.test(repo)) return null;
  return `${owner}/${repo}`;
}

export function isNewerVersion(remoteRaw: string, currentRaw: string): boolean {
  const remoteClean = remoteRaw.trim().replace(/^v/i, '').split('-')[0];
  const currentClean = currentRaw.trim().replace(/^v/i, '').split('-')[0];
  if (!remoteClean) return false;
  if (remoteClean === currentClean) return false;

  const remoteParts = remoteClean.split('.').map((p) => Number.parseInt(p.replace(/\D/g, ''), 10) || 0);
  const currentParts = currentClean.split('.').map((p) => Number.parseInt(p.replace(/\D/g, ''), 10) || 0);
  const maxLen = Math.max(remoteParts.length, currentParts.length);

  for (let i = 0; i < maxLen; i += 1) {
    const r = remoteParts[i] ?? 0;
    const c = currentParts[i] ?? 0;
    if (r > c) return true;
    if (r < c) return false;
  }
  return false;
}

export async function checkGithubUpdate(
  repoInput: string,
  currentVersion: string
): Promise<{ status: 'ok'; info: ReleaseUpdateInfo } | { status: 'no_release'; repo: string }> {
  const repo = parseGithubRepo(repoInput) || DEFAULT_GITHUB_REPO;

  type GithubReleasePayload = {
    tag_name?: string;
    name?: string;
    body?: string;
    html_url?: string;
    draft?: boolean;
    assets?: Array<{ name?: string; browser_download_url?: string }>;
  };

  let releaseData: GithubReleasePayload | null = null;

  const cacheBust = Date.now();
  const latestRes = await fetch(`https://api.github.com/repos/${repo}/releases/latest?t=${cacheBust}`, {
    cache: 'no-store',
    headers: { Accept: 'application/vnd.github+json' },
  });

  if (latestRes.status === 404 || !latestRes.ok) {
    const listRes = await fetch(`https://api.github.com/repos/${repo}/releases?per_page=10&t=${cacheBust}`, {
      cache: 'no-store',
      headers: { Accept: 'application/vnd.github+json' },
    });
    if (listRes.ok) {
      const list = (await listRes.json()) as GithubReleasePayload[];
      if (Array.isArray(list) && list.length > 0) {
        releaseData = list.find((r) => !r.draft && !r.tag_name?.includes('draft')) || list[0];
      }
    } else if (latestRes.status !== 404 && listRes.status !== 404) {
      throw new Error(`HTTP ${latestRes.status}`);
    }
    if (!releaseData) {
      return { status: 'no_release', repo };
    }
  } else {
    releaseData = await latestRes.json();
  }

  const tagName = typeof releaseData?.tag_name === 'string' ? releaseData.tag_name.trim() : '';
  const versionName =
    tagName.replace(/^v/i, '') ||
    (typeof releaseData?.name === 'string' ? releaseData.name.trim().replace(/^v/i, '') : '') ||
    currentVersion;
  const releaseName =
    (typeof releaseData?.name === 'string' && releaseData.name.trim()) ||
    tagName ||
    `v${versionName}`;
  const releaseNotes = typeof releaseData?.body === 'string' ? releaseData.body.trim() : '';
  const releaseHtmlUrl =
    typeof releaseData?.html_url === 'string' && releaseData.html_url.startsWith('https://')
      ? releaseData.html_url
      : `https://github.com/${repo}/releases`;

  let apkUrl = `https://github.com/${repo}/releases/latest/download/MyHelper-latest.apk`;
  if (Array.isArray(releaseData?.assets)) {
    const latestAsset = releaseData.assets.find((a) => a?.name === 'MyHelper-latest.apk');
    const anyApk = releaseData.assets.find(
      (a) => typeof a?.name === 'string' && a.name.toLowerCase().endsWith('.apk')
    );
    const chosen = latestAsset || anyApk;
    if (chosen?.browser_download_url?.startsWith('https://')) {
      apkUrl = chosen.browser_download_url;
    }
  }

  return {
    status: 'ok',
    info: {
      repo,
      tagName: tagName || `v${versionName}`,
      versionName,
      releaseName,
      releaseNotes,
      apkUrl,
      releaseHtmlUrl,
      isUpdateAvailable: isNewerVersion(versionName, currentVersion),
    },
  };
}
