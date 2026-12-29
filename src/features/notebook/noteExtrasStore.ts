export interface WebNoteExtras {
  images: string[];
  audioClips: string[];
  drawings: string[];
  ruled: boolean;
  bold: boolean;
  italic: boolean;
  headingLevel: 0 | 1 | 2;
  highlightColor: string;
  textColor: string;
  reminderAt: number;
  trashedAt: number;
  locked: boolean;
}

const DEFAULT_EXTRAS: WebNoteExtras = {
  images: [],
  audioClips: [],
  drawings: [],
  ruled: false,
  bold: false,
  italic: false,
  headingLevel: 0,
  highlightColor: '',
  textColor: '',
  reminderAt: 0,
  trashedAt: 0,
  locked: false,
};

const STORE_KEY = 'myhelper_note_extras_v1';
const PIN_KEY = 'myhelper_note_vault_pin_v1';

export function loadAllNoteExtras(): Record<string, WebNoteExtras> {
  try {
    const raw = localStorage.getItem(STORE_KEY);
    if (!raw) return {};
    const parsed = JSON.parse(raw) as Record<string, Partial<WebNoteExtras>>;
    const out: Record<string, WebNoteExtras> = {};
    for (const [id, v] of Object.entries(parsed)) {
      out[id] = { ...DEFAULT_EXTRAS, ...v };
    }
    return out;
  } catch {
    return {};
  }
}

export function getNoteExtras(all: Record<string, WebNoteExtras>, noteId: string): WebNoteExtras {
  return all[noteId] ? { ...DEFAULT_EXTRAS, ...all[noteId] } : { ...DEFAULT_EXTRAS };
}

export function saveAllNoteExtras(all: Record<string, WebNoteExtras>): void {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify(all));
  } catch {
    // quota fallback: ignore silently
  }
}

async function hashPin(pin: string): Promise<string> {
  const clean = pin.trim();
  if (typeof crypto !== 'undefined' && crypto.subtle) {
    const buf = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(clean));
    return Array.from(new Uint8Array(buf))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }
  return btoa(clean);
}

export function hasWebVaultPin(): boolean {
  try {
    return Boolean(localStorage.getItem(PIN_KEY));
  } catch {
    return false;
  }
}

export async function setWebVaultPin(pin: string): Promise<void> {
  const digest = await hashPin(pin);
  localStorage.setItem(PIN_KEY, digest);
}

export async function verifyWebVaultPin(pin: string): Promise<boolean> {
  const stored = localStorage.getItem(PIN_KEY);
  if (!stored) return false;
  const digest = await hashPin(pin);
  return stored === digest;
}
