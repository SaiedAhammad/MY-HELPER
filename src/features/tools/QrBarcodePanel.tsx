import React, { useRef, useState } from 'react';
import {
  Camera,
  Copy,
  Download,
  QrCode,
  ScanLine,
} from 'lucide-react';

interface QrBarcodePanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

type QrPreset = 'text' | 'url' | 'wifi' | 'phone';

export const QrBarcodePanel: React.FC<QrBarcodePanelProps> = ({ isBangla, onShowToast }) => {
  const [tab, setTab] = useState<'scan' | 'generate'>('generate');

  // Scanner
  const [scanResult, setScanResult] = useState<string>('');
  const [scanError, setScanError] = useState<string | null>(null);
  const fileRef = useRef<HTMLInputElement | null>(null);

  // Generator
  const [preset, setPreset] = useState<QrPreset>('url');
  const [textValue, setTextValue] = useState('https://');
  const [wifiSsid, setWifiSsid] = useState('');
  const [wifiPass, setWifiPass] = useState('');
  const [wifiEnc, setWifiEnc] = useState<'WPA' | 'WEP' | 'nopass'>('WPA');

  const payload =
    preset === 'wifi'
      ? `WIFI:T:${wifiEnc};S:${wifiSsid};P:${wifiPass};;`
      : preset === 'phone'
        ? `tel:${textValue.replace(/[^\d+]/g, '')}`
        : textValue.trim();

  const qrApiUrl = payload
    ? `https://api.qrserver.com/v1/create-qr-code/?size=512x512&margin=16&data=${encodeURIComponent(payload)}`
    : '';

  const handleScanImage = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setScanError(null);
    setScanResult('');
    try {
      const Detector = (window as unknown as { BarcodeDetector?: new () => { detect: (img: ImageBitmap) => Promise<Array<{ rawValue: string }>> } }).BarcodeDetector;
      if (!Detector) {
        setScanError(
          isBangla
            ? 'এই ব্রাউজারে লাইভ বারকোড স্ক্যান নেই — Android APK-তে ML Kit দিয়ে যেকোনো QR ও বারকোড স্ক্যান হবে।'
            : 'BarcodeDetector is unavailable in this browser. The Android APK uses built-in ML Kit for instant camera scanning.'
        );
        return;
      }
      const bitmap = await createImageBitmap(file);
      const detector = new Detector();
      const codes = await detector.detect(bitmap);
      if (codes.length > 0 && codes[0].rawValue) {
        setScanResult(codes[0].rawValue);
        onShowToast(isBangla ? 'QR/বারকোড স্ক্যান সম্পন্ন!' : 'Code scanned!');
      } else {
        setScanError(isBangla ? 'ছবিতে কোনো QR বা বারকোড পাওয়া যায়নি।' : 'No QR or barcode found in this image.');
      }
    } catch {
      setScanError(isBangla ? 'স্ক্যান করা যায়নি।' : 'Could not scan this image.');
    } finally {
      e.target.value = '';
    }
  };

  const handleDownloadQr = async () => {
    if (!qrApiUrl) return;
    try {
      const res = await fetch(qrApiUrl);
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `MyHelper-QR-${Date.now()}.png`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
      onShowToast(isBangla ? 'QR কোড ডাউনলোড হয়েছে!' : 'QR code downloaded!');
    } catch {
      onShowToast(isBangla ? 'ডাউনলোড করা যায়নি।' : 'Failed to download QR image.');
    }
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-1.5 p-1.5 rounded-2xl app-card border">
        <button
          type="button"
          onClick={() => setTab('generate')}
          className={`min-h-[44px] rounded-xl text-xs font-bold flex items-center justify-center gap-2 cursor-pointer ${
            tab === 'generate'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted'
          }`}
        >
          <QrCode className="w-4 h-4" />
          <span>{isBangla ? 'QR তৈরি করুন' : 'Generate QR'}</span>
        </button>
        <button
          type="button"
          onClick={() => setTab('scan')}
          className={`min-h-[44px] rounded-xl text-xs font-bold flex items-center justify-center gap-2 cursor-pointer ${
            tab === 'scan'
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-muted'
          }`}
        >
          <ScanLine className="w-4 h-4" />
          <span>{isBangla ? 'স্ক্যান করুন' : 'Scan QR'}</span>
        </button>
      </div>

      {tab === 'scan' ? (
        <div className="rounded-3xl app-card border p-6 text-center space-y-4">
          <input
            ref={fileRef}
            type="file"
            accept="image/*"
            capture="environment"
            className="hidden"
            onChange={handleScanImage}
          />
          <button
            type="button"
            onClick={() => fileRef.current?.click()}
            className="w-full min-h-[56px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-sm font-bold flex items-center justify-center gap-2 cursor-pointer helper-press"
          >
            <Camera className="w-5 h-5" />
            <span>{isBangla ? 'ক্যামেরা / ছবি থেকে স্ক্যান' : 'Scan from Camera / Image'}</span>
          </button>

          {scanError && <p className="text-xs font-semibold text-amber-600 dark:text-amber-400">{scanError}</p>}

          {scanResult && (
            <div className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-4 text-left space-y-2">
              <div className="text-[11px] font-bold app-muted">
                {isBangla ? 'স্ক্যান ফলাফল' : 'Scanned Result'}
              </div>
              <div className="text-sm font-bold break-all">{scanResult}</div>
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard?.writeText(scanResult);
                  onShowToast(isBangla ? 'কপি করা হয়েছে!' : 'Copied!');
                }}
                className="min-h-[40px] px-4 rounded-xl app-accent-soft text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>{isBangla ? 'কপি' : 'Copy'}</span>
              </button>
            </div>
          )}
        </div>
      ) : (
        <div className="rounded-3xl app-card border p-5 space-y-4">
          <div className="grid grid-cols-4 gap-1.5">
            {([
              ['url', isBangla ? 'লিংক' : 'URL'],
              ['text', isBangla ? 'টেক্সট' : 'Text'],
              ['wifi', 'Wi-Fi'],
              ['phone', isBangla ? 'ফোন' : 'Phone'],
            ] as Array<[QrPreset, string]>).map(([id, label]) => (
              <button
                key={id}
                type="button"
                onClick={() => setPreset(id)}
                className={`min-h-[38px] rounded-xl text-xs font-bold cursor-pointer ${
                  preset === id
                    ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
                    : 'app-surface-bg border border-[var(--app-border)] app-muted'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          {preset === 'wifi' ? (
            <div className="space-y-3">
              <input
                type="text"
                value={wifiSsid}
                onChange={(e) => setWifiSsid(e.target.value)}
                placeholder={isBangla ? 'Wi-Fi নাম (SSID)' : 'Wi-Fi Name (SSID)'}
                className="w-full min-h-[46px] px-4 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
              />
              <input
                type="text"
                value={wifiPass}
                onChange={(e) => setWifiPass(e.target.value)}
                placeholder={isBangla ? 'Wi-Fi পাসওয়ার্ড' : 'Wi-Fi Password'}
                className="w-full min-h-[46px] px-4 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
              />
              <select
                value={wifiEnc}
                onChange={(e) => setWifiEnc(e.target.value as 'WPA' | 'WEP' | 'nopass')}
                className="w-full min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
              >
                <option value="WPA">WPA / WPA2</option>
                <option value="WEP">WEP</option>
                <option value="nopass">Open (No Password)</option>
              </select>
            </div>
          ) : (
            <textarea
              rows={3}
              value={textValue}
              onChange={(e) => setTextValue(e.target.value)}
              placeholder={
                preset === 'url'
                  ? 'https://example.com'
                  : preset === 'phone'
                    ? '+8801XXXXXXXXX'
                    : isBangla
                      ? 'যেকোনো লেখা লিখুন...'
                      : 'Enter text...'
              }
              className="w-full p-3.5 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
            />
          )}

          {qrApiUrl && (
            <div className="flex flex-col items-center gap-3 pt-2">
              <div className="p-4 rounded-2xl bg-white shadow-sm">
                <img
                  src={qrApiUrl}
                  alt="Generated QR code"
                  referrerPolicy="no-referrer"
                  className="w-52 h-52 object-contain"
                />
              </div>
              <button
                type="button"
                onClick={handleDownloadQr}
                className="min-h-[44px] px-5 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold inline-flex items-center gap-2 cursor-pointer helper-press"
              >
                <Download className="w-4 h-4" />
                <span>{isBangla ? 'PNG ডাউনলোড করুন' : 'Download PNG'}</span>
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
