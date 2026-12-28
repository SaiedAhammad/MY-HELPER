import React, { useCallback, useEffect, useState } from 'react';
import {
  ChevronDown,
  Download,
  Menu,
  RefreshCw,
  Shield,
  SlidersHorizontal,
} from 'lucide-react';
import { StringResources } from '../../i18n/strings';

interface WebVpnServer {
  id: string;
  name: string;
  countryName: string;
  countryCode: string;
  ip: string;
  pingMs: number;
  speedMbps: number;
  sessions: number;
  ovpnConfig: string;
}

interface VpnScreenProps {
  strings: StringResources;
  onOpenMenu: () => void;
}

function countryFlag(code: string): string {
  const clean = (code || '').toUpperCase().replace(/[^A-Z]/g, '').slice(0, 2);
  if (clean.length !== 2) return '🌐';
  return String.fromCodePoint(
    clean.charCodeAt(0) - 65 + 0x1f1e6,
    clean.charCodeAt(1) - 65 + 0x1f1e6
  );
}

export const VpnScreen: React.FC<VpnScreenProps> = ({ strings, onOpenMenu }) => {
  const [servers, setServers] = useState<WebVpnServer[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selectedId, setSelectedId] = useState<string>('');
  const [showList, setShowList] = useState(true);
  const [showTools, setShowTools] = useState(false);

  const loadServers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/vpn-servers');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as { servers?: WebVpnServer[] };
      const list = data.servers || [];
      setServers(list);
      if (list.length > 0 && !selectedId) setSelectedId(list[0].id);
    } catch {
      setError('Could not load live public servers right now.');
    } finally {
      setLoading(false);
    }
  }, [selectedId]);

  useEffect(() => {
    loadServers();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const selected = servers.find((s) => s.id === selectedId) || servers[0] || null;

  const handleDownloadOvpn = (srv: WebVpnServer) => {
    const blob = new Blob([srv.ovpnConfig], { type: 'application/x-openvpn-profile' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${srv.countryCode}-${srv.ip}.ovpn`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="w-full max-w-2xl mx-auto px-4 sm:px-6 pt-5 pb-36 animate-page-enter space-y-4">
      <header className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight">{strings.vpnTitle}</h1>
          <p className="text-xs app-muted mt-0.5">{strings.vpnSubtitle}</p>
        </div>
        <button
          type="button"
          onClick={onOpenMenu}
          aria-label={strings.menuTitle}
          className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>

      <div className="rounded-3xl app-card border p-6 flex flex-col items-center text-center gap-3 soft-3d-card">
        <div className="w-24 h-24 rounded-full bg-gradient-to-br from-[#147D83] to-[#0EA5E9] flex items-center justify-center shadow-lg">
          <Shield className="w-11 h-11 text-white" />
        </div>
        <p className="text-sm font-bold">
          {selected ? `${countryFlag(selected.countryCode)} ${selected.name}` : strings.vpnTitle}
        </p>
        <p className="text-xs app-muted max-w-sm">
          {strings.vpnWebHint}
        </p>
        {selected && (
          <button
            type="button"
            onClick={() => handleDownloadOvpn(selected)}
            className="min-h-[42px] px-5 rounded-2xl app-accent-soft text-xs font-bold flex items-center gap-2 cursor-pointer helper-press"
          >
            <Download className="w-4 h-4" />
            <span>Download .ovpn ({selected.countryCode})</span>
          </button>
        )}
      </div>

      <div className="rounded-3xl app-card border p-4 soft-3d-card">
        <div className="flex items-center justify-between gap-2">
          <button
            type="button"
            onClick={() => setShowList((v) => !v)}
            className="flex items-center gap-2 text-sm font-bold cursor-pointer"
          >
            <span>{servers.length} Live Free Servers</span>
            <ChevronDown
              className={`w-4 h-4 transition-transform ${showList ? 'rotate-180' : ''}`}
            />
          </button>
          <button
            type="button"
            onClick={loadServers}
            disabled={loading}
            className="min-h-[36px] px-3 rounded-xl border text-xs font-semibold flex items-center gap-1.5 cursor-pointer helper-press"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>
        {error && <p className="mt-2 text-xs text-rose-500">{error}</p>}
        {showList && (
          <div className="mt-3 space-y-1.5 max-h-64 overflow-y-auto pr-1">
            {servers.map((srv) => {
              const active = srv.id === selected?.id;
              return (
                <button
                  key={srv.id}
                  type="button"
                  onClick={() => setSelectedId(srv.id)}
                  className={`w-full rounded-2xl px-3 py-2.5 flex items-center justify-between text-left cursor-pointer ${
                    active ? 'app-accent-soft' : 'hover:bg-black/5 dark:hover:bg-white/5'
                  }`}
                >
                  <div className="flex items-center gap-2.5 min-w-0">
                    <span className="text-lg">{countryFlag(srv.countryCode)}</span>
                    <div className="min-w-0">
                      <p className="text-xs font-bold truncate">{srv.name}</p>
                      <p className="text-[11px] app-muted">
                        {srv.pingMs} ms · {srv.speedMbps} Mbps · {srv.sessions} users
                      </p>
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>

      <div className="rounded-3xl app-card border p-4 soft-3d-card">
        <button
          type="button"
          onClick={() => setShowTools((v) => !v)}
          className="w-full flex items-center justify-between text-sm font-bold cursor-pointer"
        >
          <span className="flex items-center gap-2">
            <SlidersHorizontal className="w-4 h-4 app-accent-text" />
            {strings.vpnMoreTools}
          </span>
          <ChevronDown
            className={`w-4 h-4 transition-transform ${showTools ? 'rotate-180' : ''}`}
          />
        </button>
        {showTools && (
          <ul className="mt-3 pt-3 border-t border-[var(--app-border)] space-y-2 text-xs app-muted">
            <li>• DNS &amp; AdGuard Ad Blocker (Android APK)</li>
            <li>• Split Tunneling — choose apps to bypass VPN</li>
            <li>• Kill Switch (Android Always-on VPN)</li>
            <li>• Live Speed Test &amp; Data Usage History</li>
          </ul>
        )}
      </div>
    </div>
  );
};
