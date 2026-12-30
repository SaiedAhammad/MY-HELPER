import React, { useState } from 'react';
import { Activity, ArrowDown, ArrowUp, Gauge } from 'lucide-react';

interface SpeedResult {
  id: string;
  pingMs: number;
  downloadMbps: number;
  uploadMbps: number;
  at: string;
}

const HISTORY_KEY = 'myhelper_speed_history_v1';

function loadHistory(): SpeedResult[] {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    return raw ? (JSON.parse(raw) as SpeedResult[]) : [];
  } catch {
    return [];
  }
}

interface SpeedTestPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const SpeedTestPanel: React.FC<SpeedTestPanelProps> = ({ isBangla, onShowToast }) => {
  const [testing, setTesting] = useState(false);
  const [stage, setStage] = useState('');
  const [pingMs, setPingMs] = useState<number | null>(null);
  const [downloadMbps, setDownloadMbps] = useState<number | null>(null);
  const [uploadMbps, setUploadMbps] = useState<number | null>(null);
  const [history, setHistory] = useState<SpeedResult[]>(() => loadHistory());

  const runTest = async () => {
    setTesting(true);
    setPingMs(null);
    setDownloadMbps(null);
    setUploadMbps(null);
    try {
      // 1. Ping test
      setStage(isBangla ? 'পিং মাপা হচ্ছে...' : 'Measuring ping...');
      const samples: number[] = [];
      for (let i = 0; i < 3; i++) {
        const t0 = performance.now();
        await fetch(`https://speed.cloudflare.com/__down?bytes=0&t=${Date.now()}_${i}`, {
          cache: 'no-store',
        });
        samples.push(performance.now() - t0);
      }
      const avgPing = Math.max(1, Math.round(samples.reduce((a, b) => a + b, 0) / samples.length));
      setPingMs(avgPing);

      // 2. Download test (5 MB)
      setStage(isBangla ? 'ডাউনলোড স্পিড মাপা হচ্ছে...' : 'Testing download speed...');
      const dlBytes = 5_000_000;
      const tDl0 = performance.now();
      const res = await fetch(`https://speed.cloudflare.com/__down?bytes=${dlBytes}&t=${Date.now()}`, {
        cache: 'no-store',
      });
      const blob = await res.blob();
      const dlSec = Math.max(0.05, (performance.now() - tDl0) / 1000);
      const dlMbps = Number(((blob.size * 8) / (dlSec * 1_000_000)).toFixed(2));
      setDownloadMbps(dlMbps);

      // 3. Upload test (1 MB)
      setStage(isBangla ? 'আপলোড স্পিড মাপা হচ্ছে...' : 'Testing upload speed...');
      const upPayload = new Uint8Array(1_000_000);
      const tUp0 = performance.now();
      await fetch('https://speed.cloudflare.com/__up', {
        method: 'POST',
        body: upPayload,
      }).catch(() => undefined);
      const upSec = Math.max(0.05, (performance.now() - tUp0) / 1000);
      const upMbps = Number(((upPayload.byteLength * 8) / (upSec * 1_000_000)).toFixed(2));
      setUploadMbps(upMbps);

      const entry: SpeedResult = {
        id: `sp_${Date.now()}`,
        pingMs: avgPing,
        downloadMbps: dlMbps,
        uploadMbps: upMbps,
        at: new Date().toLocaleTimeString(),
      };
      const next = [entry, ...history].slice(0, 8);
      setHistory(next);
      localStorage.setItem(HISTORY_KEY, JSON.stringify(next));
      setStage(isBangla ? 'সম্পন্ন!' : 'Complete!');
    } catch {
      setStage('');
      onShowToast(isBangla ? 'স্পিড টেস্ট ব্যর্থ হয়েছে। ইন্টারনেট সংযোগ দেখুন।' : 'Speed test failed. Check connection.');
    } finally {
      setTesting(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-6 text-center space-y-5">
        <div className="w-16 h-16 mx-auto rounded-2xl app-accent-soft flex items-center justify-center">
          <Gauge className="w-8 h-8" />
        </div>

        <div className="grid grid-cols-3 gap-3">
          <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3.5">
            <div className="text-[11px] app-muted flex items-center justify-center gap-1">
              <Activity className="w-3.5 h-3.5" /> Ping
            </div>
            <div className="mt-1 text-lg font-extrabold tabular-nums">
              {pingMs !== null ? `${pingMs} ms` : '—'}
            </div>
          </div>
          <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3.5">
            <div className="text-[11px] app-muted flex items-center justify-center gap-1">
              <ArrowDown className="w-3.5 h-3.5" /> Download
            </div>
            <div className="mt-1 text-lg font-extrabold tabular-nums text-emerald-500">
              {downloadMbps !== null ? `${downloadMbps}` : '—'}
            </div>
            <div className="text-[10px] app-muted">Mbps</div>
          </div>
          <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3.5">
            <div className="text-[11px] app-muted flex items-center justify-center gap-1">
              <ArrowUp className="w-3.5 h-3.5" /> Upload
            </div>
            <div className="mt-1 text-lg font-extrabold tabular-nums text-sky-500">
              {uploadMbps !== null ? `${uploadMbps}` : '—'}
            </div>
            <div className="text-[10px] app-muted">Mbps</div>
          </div>
        </div>

        {stage && <div className="text-xs font-semibold app-muted">{stage}</div>}

        <button
          type="button"
          disabled={testing}
          onClick={runTest}
          className="w-full min-h-[50px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold cursor-pointer helper-press disabled:opacity-60"
        >
          {testing
            ? isBangla
              ? 'টেস্ট চলছে...'
              : 'Testing...'
            : isBangla
              ? 'স্পিড টেস্ট শুরু করুন'
              : 'Start Speed Test'}
        </button>
      </div>

      {history.length > 0 && (
        <div className="rounded-3xl app-card border p-4 space-y-2">
          <div className="text-xs font-extrabold px-1">
            {isBangla ? 'সাম্প্রতিক ফলাফল' : 'Recent Tests'}
          </div>
          {history.map((h) => (
            <div key={h.id} className="py-2 px-1 flex items-center justify-between text-xs border-b border-[var(--app-border)] last:border-b-0 tabular-nums">
              <span className="app-muted">{h.at}</span>
              <span className="font-bold">
                {h.pingMs} ms · ↓ {h.downloadMbps} · ↑ {h.uploadMbps} Mbps
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
