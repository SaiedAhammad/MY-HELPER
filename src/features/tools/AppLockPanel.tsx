import React, { useState } from 'react';
import { Fingerprint, Lock, ShieldCheck } from 'lucide-react';

const APP_LOCK_KEY = 'myhelper_applock_v1';

interface AppLockState {
  enabled: boolean;
  pinHash: string;
  biometric: boolean;
}

async function hashPin(pin: string): Promise<string> {
  const data = new TextEncoder().encode(`myhelper_pin_${pin}`);
  const buf = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function loadLockState(): AppLockState {
  try {
    const raw = localStorage.getItem(APP_LOCK_KEY);
    if (!raw) return { enabled: false, pinHash: '', biometric: true };
    return JSON.parse(raw) as AppLockState;
  } catch {
    return { enabled: false, pinHash: '', biometric: true };
  }
}

interface AppLockPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const AppLockPanel: React.FC<AppLockPanelProps> = ({ isBangla, onShowToast }) => {
  const [state, setState] = useState<AppLockState>(() => loadLockState());
  const [pin, setPin] = useState('');
  const [confirm, setConfirm] = useState('');

  const saveState = (next: AppLockState) => {
    setState(next);
    localStorage.setItem(APP_LOCK_KEY, JSON.stringify(next));
  };

  const handleSavePin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!/^\d{4,8}$/.test(pin)) {
      onShowToast(isBangla ? '৪ থেকে ৮ সংখ্যার পিন দিন।' : 'Enter a 4–8 digit numeric PIN.');
      return;
    }
    if (pin !== confirm) {
      onShowToast(isBangla ? 'পিন দুটি মেলেনি।' : 'PINs do not match.');
      return;
    }
    const pinHash = await hashPin(pin);
    saveState({ enabled: true, pinHash, biometric: state.biometric });
    setPin('');
    setConfirm('');
    onShowToast(isBangla ? 'অ্যাপ লক চালু হয়েছে!' : 'App Lock enabled!');
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="w-12 h-12 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <div>
            <div className="text-sm font-extrabold">
              {isBangla ? 'অ্যাপ লক (PIN ও ফিঙ্গারপ্রিন্ট)' : 'App Lock (PIN & Fingerprint)'}
            </div>
            <div className="text-xs app-muted">
              {state.enabled
                ? isBangla
                  ? 'সক্রিয় আছে'
                  : 'Currently active'
                : isBangla
                  ? 'বন্ধ আছে'
                  : 'Currently disabled'}
            </div>
          </div>
        </div>
        {state.enabled && (
          <button
            type="button"
            onClick={() => {
              saveState({ enabled: false, pinHash: '', biometric: state.biometric });
              onShowToast(isBangla ? 'অ্যাপ লক বন্ধ করা হয়েছে।' : 'App Lock turned off.');
            }}
            className="min-h-[40px] px-3.5 rounded-xl bg-rose-500/15 text-rose-500 text-xs font-bold cursor-pointer"
          >
            {isBangla ? 'বন্ধ করুন' : 'Disable'}
          </button>
        )}
      </div>

      <div className="rounded-3xl app-card border p-5 flex items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Fingerprint className="w-5 h-5 app-accent-text" />
          <div>
            <div className="text-xs font-bold">
              {isBangla ? 'ফিঙ্গারপ্রিন্ট আনলক (Android)' : 'Fingerprint Unlock (Android)'}
            </div>
            <div className="text-[11px] app-muted">
              {isBangla
                ? 'ফোনের বায়োমেট্রিক দিয়ে অ্যাপ ও লকার খুলুন'
                : 'Use device biometrics on the Android APK'}
            </div>
          </div>
        </div>
        <button
          type="button"
          onClick={() => saveState({ ...state, biometric: !state.biometric })}
          className={`min-h-[36px] px-3.5 rounded-xl text-xs font-bold cursor-pointer ${
            state.biometric
              ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black'
              : 'app-surface-bg border border-[var(--app-border)] app-muted'
          }`}
        >
          {state.biometric ? (isBangla ? 'চালু' : 'ON') : isBangla ? 'বন্ধ' : 'OFF'}
        </button>
      </div>

      <form onSubmit={handleSavePin} className="rounded-3xl app-card border p-5 space-y-3">
        <div className="flex items-center gap-2 text-sm font-extrabold">
          <Lock className="w-4 h-4" />
          <span>{state.enabled ? (isBangla ? 'পিন পরিবর্তন করুন' : 'Change PIN') : isBangla ? 'নতুন পিন সেট করুন' : 'Set App Lock PIN'}</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input
            type="password"
            inputMode="numeric"
            value={pin}
            onChange={(e) => setPin(e.target.value.replace(/\D/g, '').slice(0, 8))}
            placeholder={isBangla ? '৪–৮ সংখ্যার পিন' : '4–8 digit PIN'}
            className="min-h-[46px] px-4 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm font-mono tracking-widest"
          />
          <input
            type="password"
            inputMode="numeric"
            value={confirm}
            onChange={(e) => setConfirm(e.target.value.replace(/\D/g, '').slice(0, 8))}
            placeholder={isBangla ? 'পুনরায় পিন লিখুন' : 'Confirm PIN'}
            className="min-h-[46px] px-4 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm font-mono tracking-widest"
          />
        </div>
        <button
          type="submit"
          className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold cursor-pointer helper-press"
        >
          {isBangla ? 'পিন সেভ ও চালু করুন' : 'Save PIN & Enable Lock'}
        </button>
      </form>
    </div>
  );
};
