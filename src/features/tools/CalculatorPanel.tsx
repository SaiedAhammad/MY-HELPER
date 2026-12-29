import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  ChevronDown,
  Clock,
  Delete,
  MapPin,
  MoreVertical,
  RefreshCw,
  Search,
  Trash2,
  X,
} from 'lucide-react';

type CalcView = 'standard' | 'scientific' | 'history' | 'currency' | 'unit';
type UnitCategory =
  | 'Length'
  | 'Area'
  | 'Volume'
  | 'Time'
  | 'Temperature'
  | 'Weight'
  | 'Speed'
  | 'Data';

interface HistoryEntry {
  id: string;
  expr: string;
  result: string;
  timestamp: number;
}

interface CurrencyMeta {
  code: string;
  name: string;
  flagCode: string;
}

const CURRENCIES: CurrencyMeta[] = [
  { code: 'BDT', name: 'Bangladeshi Taka', flagCode: 'BD' },
  { code: 'USD', name: 'US Dollar', flagCode: 'US' },
  { code: 'EUR', name: 'Euro', flagCode: 'EU' },
  { code: 'GBP', name: 'British Pound', flagCode: 'GB' },
  { code: 'AED', name: 'United Arab Emirates Dirham', flagCode: 'AE' },
  { code: 'AFN', name: 'Afghani', flagCode: 'AF' },
  { code: 'ALL', name: 'Albanian Lek', flagCode: 'AL' },
  { code: 'AMD', name: 'Armenian Dram', flagCode: 'AM' },
  { code: 'AOA', name: 'Angolan Kwanza', flagCode: 'AO' },
  { code: 'ARS', name: 'Argentine Peso', flagCode: 'AR' },
  { code: 'AUD', name: 'Australian Dollar', flagCode: 'AU' },
  { code: 'AZN', name: 'Azerbaijani Manat', flagCode: 'AZ' },
  { code: 'BHD', name: 'Bahraini Dinar', flagCode: 'BH' },
  { code: 'BRL', name: 'Brazilian Real', flagCode: 'BR' },
  { code: 'BSD', name: 'Bahamian Dollar', flagCode: 'BS' },
  { code: 'BTN', name: 'Bhutanese Ngultrum', flagCode: 'BT' },
  { code: 'BWP', name: 'Botswana Pula', flagCode: 'BW' },
  { code: 'BYN', name: 'Belarusian Ruble', flagCode: 'BY' },
  { code: 'BZD', name: 'Belize Dollar', flagCode: 'BZ' },
  { code: 'CAD', name: 'Canadian Dollar', flagCode: 'CA' },
  { code: 'CHF', name: 'Swiss Franc', flagCode: 'CH' },
  { code: 'CLP', name: 'Chilean Peso', flagCode: 'CL' },
  { code: 'CNY', name: 'Chinese Yuan', flagCode: 'CN' },
  { code: 'COP', name: 'Colombian Peso', flagCode: 'CO' },
  { code: 'CZK', name: 'Czech Koruna', flagCode: 'CZ' },
  { code: 'DKK', name: 'Danish Krone', flagCode: 'DK' },
  { code: 'EGP', name: 'Egyptian Pound', flagCode: 'EG' },
  { code: 'HKD', name: 'Hong Kong Dollar', flagCode: 'HK' },
  { code: 'HUF', name: 'Hungarian Forint', flagCode: 'HU' },
  { code: 'IDR', name: 'Indonesian Rupiah', flagCode: 'ID' },
  { code: 'ILS', name: 'Israeli New Shekel', flagCode: 'IL' },
  { code: 'INR', name: 'Indian Rupee', flagCode: 'IN' },
  { code: 'IQD', name: 'Iraqi Dinar', flagCode: 'IQ' },
  { code: 'JPY', name: 'Japanese Yen', flagCode: 'JP' },
  { code: 'KES', name: 'Kenyan Shilling', flagCode: 'KE' },
  { code: 'KRW', name: 'South Korean Won', flagCode: 'KR' },
  { code: 'KWD', name: 'Kuwaiti Dinar', flagCode: 'KW' },
  { code: 'LKR', name: 'Sri Lankan Rupee', flagCode: 'LK' },
  { code: 'MAD', name: 'Moroccan Dirham', flagCode: 'MA' },
  { code: 'MXN', name: 'Mexican Peso', flagCode: 'MX' },
  { code: 'MYR', name: 'Malaysian Ringgit', flagCode: 'MY' },
  { code: 'NGN', name: 'Nigerian Naira', flagCode: 'NG' },
  { code: 'NOK', name: 'Norwegian Krone', flagCode: 'NO' },
  { code: 'NPR', name: 'Nepalese Rupee', flagCode: 'NP' },
  { code: 'NZD', name: 'New Zealand Dollar', flagCode: 'NZ' },
  { code: 'OMR', name: 'Omani Rial', flagCode: 'OM' },
  { code: 'PHP', name: 'Philippine Peso', flagCode: 'PH' },
  { code: 'PKR', name: 'Pakistani Rupee', flagCode: 'PK' },
  { code: 'PLN', name: 'Polish Zloty', flagCode: 'PL' },
  { code: 'QAR', name: 'Qatari Riyal', flagCode: 'QA' },
  { code: 'RON', name: 'Romanian Leu', flagCode: 'RO' },
  { code: 'RUB', name: 'Russian Ruble', flagCode: 'RU' },
  { code: 'SAR', name: 'Saudi Riyal', flagCode: 'SA' },
  { code: 'SEK', name: 'Swedish Krona', flagCode: 'SE' },
  { code: 'SGD', name: 'Singapore Dollar', flagCode: 'SG' },
  { code: 'THB', name: 'Thai Baht', flagCode: 'TH' },
  { code: 'TRY', name: 'Turkish Lira', flagCode: 'TR' },
  { code: 'TWD', name: 'New Taiwan Dollar', flagCode: 'TW' },
  { code: 'UAH', name: 'Ukrainian Hryvnia', flagCode: 'UA' },
  { code: 'VND', name: 'Vietnamese Dong', flagCode: 'VN' },
  { code: 'ZAR', name: 'South African Rand', flagCode: 'ZA' },
];

const COMMON_CURRENCY_CODES = ['BDT', 'USD', 'EUR', 'GBP', 'SAR', 'AED', 'INR'];

const FALLBACK_RATES_USD: Record<string, number> = {
  USD: 1,
  BDT: 121.5,
  EUR: 0.92,
  GBP: 0.79,
  SAR: 3.75,
  AED: 3.67,
  INR: 84.5,
  PKR: 278.5,
  CAD: 1.39,
  AUD: 1.54,
  SGD: 1.34,
  MYR: 4.44,
  JPY: 152,
  KRW: 1390,
  CNY: 7.24,
  QAR: 3.64,
  KWD: 0.307,
  OMR: 0.385,
  BHD: 0.376,
  CHF: 0.88,
  SEK: 10.6,
  NOK: 11.0,
  TRY: 34.4,
};

interface UnitDef {
  id: string;
  label: string;
  symbol: string;
  factor: number; // to base unit (ignored for Temperature)
}

const UNIT_DEFS: Record<UnitCategory, UnitDef[]> = {
  Length: [
    { id: 'ft', label: 'Foot', symbol: 'ft', factor: 0.3048 },
    { id: 'cm', label: 'Centimeter', symbol: 'cm', factor: 0.01 },
    { id: 'in', label: 'Inch', symbol: 'in', factor: 0.0254 },
    { id: 'm', label: 'Meter', symbol: 'm', factor: 1 },
    { id: 'km', label: 'Kilometer', symbol: 'km', factor: 1000 },
    { id: 'mm', label: 'Millimeter', symbol: 'mm', factor: 0.001 },
    { id: 'yd', label: 'Yard', symbol: 'yd', factor: 0.9144 },
    { id: 'mi', label: 'Mile', symbol: 'mi', factor: 1609.344 },
  ],
  Area: [
    { id: 'ac', label: 'Acre', symbol: 'ac', factor: 4046.8564224 },
    { id: 'm2', label: 'Square Meter', symbol: 'm²', factor: 1 },
    { id: 'are', label: 'Are', symbol: 'a', factor: 100 },
    { id: 'sqft', label: 'Square Foot', symbol: 'ft²', factor: 0.09290304 },
    { id: 'ha', label: 'Hectare', symbol: 'ha', factor: 10000 },
    { id: 'km2', label: 'Square Kilometer', symbol: 'km²', factor: 1000000 },
    { id: 'sqin', label: 'Square Inch', symbol: 'in²', factor: 0.00064516 },
    { id: 'dec', label: 'Decimal (Shotok)', symbol: 'dec', factor: 40.468564224 },
    { id: 'katha', label: 'Katha', symbol: 'katha', factor: 66.8901888 },
  ],
  Volume: [
    { id: 'l', label: 'Liter', symbol: 'L', factor: 1 },
    { id: 'ml', label: 'Milliliter', symbol: 'mL', factor: 0.001 },
    { id: 'm3', label: 'Cubic Meter', symbol: 'm³', factor: 1000 },
    { id: 'gal', label: 'US Gallon', symbol: 'gal', factor: 3.785411784 },
    { id: 'floz', label: 'Fluid Ounce', symbol: 'fl oz', factor: 0.0295735296 },
    { id: 'cup', label: 'Cup', symbol: 'cup', factor: 0.2365882365 },
  ],
  Time: [
    { id: 'hr', label: 'Hour', symbol: 'h', factor: 3600 },
    { id: 'min', label: 'Minute', symbol: 'min', factor: 60 },
    { id: 's', label: 'Second', symbol: 's', factor: 1 },
    { id: 'day', label: 'Day', symbol: 'd', factor: 86400 },
    { id: 'wk', label: 'Week', symbol: 'wk', factor: 604800 },
    { id: 'ms', label: 'Millisecond', symbol: 'ms', factor: 0.001 },
  ],
  Temperature: [
    { id: 'c', label: 'Celsius', symbol: '°C', factor: 1 },
    { id: 'f', label: 'Fahrenheit', symbol: '°F', factor: 1 },
    { id: 'k', label: 'Kelvin', symbol: 'K', factor: 1 },
  ],
  Weight: [
    { id: 'kg', label: 'Kilogram', symbol: 'kg', factor: 1 },
    { id: 'g', label: 'Gram', symbol: 'g', factor: 0.001 },
    { id: 'lb', label: 'Pound', symbol: 'lb', factor: 0.45359237 },
    { id: 'oz', label: 'Ounce', symbol: 'oz', factor: 0.028349523125 },
    { id: 't', label: 'Metric Ton', symbol: 't', factor: 1000 },
    { id: 'mg', label: 'Milligram', symbol: 'mg', factor: 0.000001 },
  ],
  Speed: [
    { id: 'kmh', label: 'km/h', symbol: 'km/h', factor: 1 / 3.6 },
    { id: 'ms', label: 'm/s', symbol: 'm/s', factor: 1 },
    { id: 'mph', label: 'mph', symbol: 'mph', factor: 0.44704 },
    { id: 'kn', label: 'Knot', symbol: 'kn', factor: 0.514444 },
  ],
  Data: [
    { id: 'gb', label: 'Gigabyte', symbol: 'GB', factor: 1024 * 1024 * 1024 },
    { id: 'mb', label: 'Megabyte', symbol: 'MB', factor: 1024 * 1024 },
    { id: 'kb', label: 'Kilobyte', symbol: 'KB', factor: 1024 },
    { id: 'tb', label: 'Terabyte', symbol: 'TB', factor: 1024 ** 4 },
    { id: 'b', label: 'Byte', symbol: 'B', factor: 1 },
  ],
};

const UNIT_CATEGORIES: UnitCategory[] = [
  'Length',
  'Area',
  'Volume',
  'Time',
  'Temperature',
  'Weight',
  'Speed',
  'Data',
];

function flagEmoji(code: string): string {
  const c = (code || '').toUpperCase().slice(0, 2);
  if (c.length !== 2) return '🌐';
  return String.fromCodePoint(c.charCodeAt(0) - 65 + 0x1f1e6, c.charCodeAt(1) - 65 + 0x1f1e6);
}

function formatNumberPretty(num: number): string {
  if (!Number.isFinite(num)) return 'Error';
  if (Math.abs(num) === 0) return '0';
  const abs = Math.abs(num);
  if (abs >= 1e12 || (abs > 0 && abs < 1e-8)) {
    return num.toExponential(6).replace(/\.?0+e/, 'e');
  }
  const rounded = Number(num.toPrecision(12));
  const [intPart, decPart] = rounded.toString().split('.');
  const formattedInt = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return decPart ? `${formattedInt}.${decPart}` : formattedInt;
}

function formatExpressionDisplay(expr: string): string {
  return expr.replace(/\d+(?:\.\d+)?/g, (m) => {
    const [i, d] = m.split('.');
    const gi = i.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
    return d !== undefined ? `${gi}.${d}` : gi;
  });
}

function factorial(n: number): number {
  if (n < 0 || !Number.isFinite(n)) return NaN;
  if (n > 170) return Infinity;
  if (Math.floor(n) !== n) return NaN;
  let r = 1;
  for (let i = 2; i <= n; i++) r *= i;
  return r;
}

// Safe recursive-descent math expression evaluator (no eval / Function)
function evaluateMath(raw: string, useDeg: boolean): number | null {
  const s = raw
    .replace(/×/g, '*')
    .replace(/÷/g, '/')
    .replace(/−/g, '-')
    .replace(/,/g, '')
    .replace(/\s+/g, '');
  if (!s) return null;

  // Auto-close unmatched '('
  const openCount = (s.match(/\(/g) || []).length;
  const closeCount = (s.match(/\)/g) || []).length;
  const balanced = s + ')'.repeat(Math.max(0, openCount - closeCount));

  let pos = 0;
  const peek = () => balanced[pos] || '';

  const toRad = (v: number) => (useDeg ? (v * Math.PI) / 180 : v);
  const fromRad = (v: number) => (useDeg ? (v * 180) / Math.PI : v);

  function parseExpression(): number {
    let val = parseTerm();
    while (peek() === '+' || peek() === '-') {
      const op = balanced[pos++];
      const rhs = parseTerm();
      val = op === '+' ? val + rhs : val - rhs;
    }
    return val;
  }

  function parseTerm(): number {
    let val = parsePower();
    while (peek() === '*' || peek() === '/') {
      const op = balanced[pos++];
      const rhs = parsePower();
      val = op === '*' ? val * rhs : val / rhs;
    }
    return val;
  }

  function parsePower(): number {
    let base = parseUnary();
    if (peek() === '^') {
      pos++;
      const exp = parsePower();
      base = Math.pow(base, exp);
    }
    return base;
  }

  function parseUnary(): number {
    if (peek() === '-') {
      pos++;
      return -parseUnary();
    }
    if (peek() === '+') {
      pos++;
      return parseUnary();
    }
    return parsePostfix();
  }

  function parsePostfix(): number {
    let val = parsePrimary();
    while (peek() === '!' || peek() === '%') {
      const op = balanced[pos++];
      if (op === '!') val = factorial(val);
      if (op === '%') val = val / 100;
    }
    return val;
  }

  function parsePrimary(): number {
    if (peek() === '(') {
      pos++;
      const val = parseExpression();
      if (peek() === ')') pos++;
      return val;
    }
    if (peek() === 'π') {
      pos++;
      return Math.PI;
    }
    if (peek() === 'e' && !/[a-zA-Z]/.test(balanced[pos + 1] || '')) {
      pos++;
      return Math.E;
    }
    if (peek() === '√') {
      pos++;
      return Math.sqrt(parseUnary());
    }
    // Named functions
    const rest = balanced.slice(pos);
    const fnMatch = rest.match(/^(asin|acos|atan|sin|cos|tan|log|ln)\(/);
    if (fnMatch) {
      const fn = fnMatch[1];
      pos += fn.length + 1;
      const arg = parseExpression();
      if (peek() === ')') pos++;
      switch (fn) {
        case 'sin':
          return Math.sin(toRad(arg));
        case 'cos':
          return Math.cos(toRad(arg));
        case 'tan':
          return Math.tan(toRad(arg));
        case 'asin':
          return fromRad(Math.asin(arg));
        case 'acos':
          return fromRad(Math.acos(arg));
        case 'atan':
          return fromRad(Math.atan(arg));
        case 'log':
          return Math.log10(arg);
        case 'ln':
          return Math.log(arg);
      }
    }
    const numMatch = rest.match(/^(?:\d+\.?\d*|\.\d+)/);
    if (numMatch) {
      pos += numMatch[0].length;
      return Number.parseFloat(numMatch[0]);
    }
    throw new Error('Syntax');
  }

  try {
    const out = parseExpression();
    if (pos < balanced.length || !Number.isFinite(out)) return null;
    return out;
  } catch {
    return null;
  }
}

function convertTemperature(value: number, fromId: string, toId: string): number {
  if (fromId === toId) return value;
  const c =
    fromId === 'c' ? value : fromId === 'f' ? ((value - 32) * 5) / 9 : value - 273.15;
  return toId === 'c' ? c : toId === 'f' ? (c * 9) / 5 + 32 : c + 273.15;
}

const HISTORY_KEY = 'myhelper_calc_history_v1';
const RATES_KEY = 'myhelper_fx_rates_v1';

interface CalculatorPanelProps {
  onClose: () => void;
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const CalculatorPanel: React.FC<CalculatorPanelProps> = ({
  onClose,
  isBangla,
  onShowToast,
}) => {
  const [view, setView] = useState<CalcView>('standard');
  const [expr, setExpr] = useState('');
  const [justEvaluated, setJustEvaluated] = useState(false);
  const [useDeg, setUseDeg] = useState(false);
  const [invMode, setInvMode] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [history, setHistory] = useState<HistoryEntry[]>(() => {
    try {
      const raw = localStorage.getItem(HISTORY_KEY);
      return raw ? (JSON.parse(raw) as HistoryEntry[]) : [];
    } catch {
      return [];
    }
  });

  // Currency converter state
  const [fxRates, setFxRates] = useState<Record<string, number>>(() => {
    try {
      const raw = localStorage.getItem(RATES_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as { rates?: Record<string, number> };
        if (parsed.rates) return { ...FALLBACK_RATES_USD, ...parsed.rates };
      }
    } catch {
      // ignore
    }
    return FALLBACK_RATES_USD;
  });
  const [fxUpdatedAt, setFxUpdatedAt] = useState<string>(() => {
    try {
      const raw = localStorage.getItem(RATES_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as { updatedAt?: string };
        if (parsed.updatedAt) return parsed.updatedAt;
      }
    } catch {
      // ignore
    }
    return '';
  });
  const [fxLoading, setFxLoading] = useState(false);
  const [selectedCurrencies, setSelectedCurrencies] = useState<[string, string, string]>([
    'BDT',
    'USD',
    'EUR',
  ]);
  const [activeFxIdx, setActiveFxIdx] = useState(0);
  const [fxInput, setFxInput] = useState('100');
  const [fxPickerIdx, setFxPickerIdx] = useState<number | null>(null);
  const [fxSearch, setFxSearch] = useState('');
  const fxListRef = useRef<HTMLDivElement>(null);

  // Unit converter state
  const [unitCategory, setUnitCategory] = useState<UnitCategory>('Length');
  const [selectedUnits, setSelectedUnits] = useState<[string, string, string]>([
    'ft',
    'cm',
    'in',
  ]);
  const [activeUnitIdx, setActiveUnitIdx] = useState(0);
  const [unitInput, setUnitInput] = useState('1');
  const [unitPickerIdx, setUnitPickerIdx] = useState<number | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem(HISTORY_KEY, JSON.stringify(history.slice(0, 60)));
    } catch {
      // ignore
    }
  }, [history]);

  const fetchRates = useCallback(async () => {
    setFxLoading(true);
    try {
      const res = await fetch('https://open.er-api.com/v6/latest/USD');
      if (!res.ok) throw new Error('Network');
      const data = (await res.json()) as { rates?: Record<string, number> };
      if (data.rates) {
        const merged = { ...FALLBACK_RATES_USD, ...data.rates };
        const now = new Date();
        const stamp = `${now.getFullYear()}/${String(now.getMonth() + 1).padStart(2, '0')}/${String(now.getDate()).padStart(2, '0')} ${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
        setFxRates(merged);
        setFxUpdatedAt(stamp);
        try {
          localStorage.setItem(RATES_KEY, JSON.stringify({ rates: merged, updatedAt: stamp }));
        } catch {
          // ignore
        }
      }
    } catch {
      onShowToast(isBangla ? 'ক্যাশ করা রেট ব্যবহার হচ্ছে' : 'Using cached exchange rates');
    } finally {
      setFxLoading(false);
    }
  }, [isBangla, onShowToast]);

  useEffect(() => {
    if (view === 'currency' && !fxUpdatedAt) {
      fetchRates();
    }
  }, [view, fxUpdatedAt, fetchRates]);

  const liveResult = useMemo(() => {
    if (!expr) return '';
    const v = evaluateMath(expr, useDeg);
    if (v === null) return '';
    return formatNumberPretty(v);
  }, [expr, useDeg]);

  const appendToken = (token: string) => {
    setMenuOpen(false);
    const isDigitOrDot = /^[0-9.]$/.test(token);
    if (justEvaluated && isDigitOrDot) {
      setExpr(token === '.' ? '0.' : token);
      setJustEvaluated(false);
      return;
    }
    setJustEvaluated(false);
    setExpr((prev) => {
      if (['+', '−', '×', '÷', '^'].includes(token)) {
        if (!prev) return token === '−' ? '−' : '';
        if (['+', '−', '×', '÷', '^'].includes(prev.slice(-1))) {
          return prev.slice(0, -1) + token;
        }
      }
      return prev + token;
    });
  };

  const handleEquals = () => {
    if (!expr) return;
    const v = evaluateMath(expr, useDeg);
    if (v === null) {
      onShowToast(isBangla ? 'সঠিক সমীকরণ দিন' : 'Invalid expression');
      return;
    }
    const formatted = formatNumberPretty(v);
    const entry: HistoryEntry = {
      id: `${Date.now()}`,
      expr: formatExpressionDisplay(expr),
      result: formatted,
      timestamp: Date.now(),
    };
    setHistory((prev) => [entry, ...prev].slice(0, 60));
    setExpr(formatted.replace(/,/g, ''));
    setJustEvaluated(true);
    if (view === 'history') setView('standard');
  };

  const handleBackspace = () => {
    setJustEvaluated(false);
    setExpr((prev) => {
      const fnEnds = ['asin(', 'acos(', 'atan(', 'sin(', 'cos(', 'tan(', 'log(', 'ln('];
      for (const f of fnEnds) {
        if (prev.endsWith(f)) return prev.slice(0, -f.length);
      }
      return prev.slice(0, -1);
    });
  };

  const handleClear = () => {
    setExpr('');
    setJustEvaluated(false);
  };

  const switchUnitCategory = (cat: UnitCategory) => {
    setUnitCategory(cat);
    const defs = UNIT_DEFS[cat];
    setSelectedUnits([defs[0].id, defs[1].id, defs[2]?.id || defs[0].id]);
    setActiveUnitIdx(0);
    setUnitInput('1');
  };

  const handlePadDigit = (key: string, target: 'fx' | 'unit') => {
    const setter = target === 'fx' ? setFxInput : setUnitInput;
    setter((prev) => {
      if (key === 'AC') return '0';
      if (key === 'DEL') return prev.length <= 1 ? '0' : prev.slice(0, -1);
      if (key === '.') return prev.includes('.') ? prev : `${prev}.`;
      if (prev === '0') return key === '00' ? '0' : key;
      if (prev.length >= 16) return prev;
      return prev + key;
    });
  };

  const computedFxValue = (rowIdx: number): string => {
    if (rowIdx === activeFxIdx) return formatExpressionDisplay(fxInput);
    const num = Number.parseFloat(fxInput);
    if (!Number.isFinite(num)) return '0';
    const fromCode = selectedCurrencies[activeFxIdx];
    const toCode = selectedCurrencies[rowIdx];
    const fromRate = fxRates[fromCode] || 1;
    const toRate = fxRates[toCode] || 1;
    const converted = (num / fromRate) * toRate;
    if (converted === 0) return '0';
    const decimals = Math.abs(converted) < 1 ? 4 : Math.abs(converted) < 100 ? 4 : 2;
    return converted.toFixed(decimals).replace(/\.?0+$/, '').replace(/\B(?=(\d{3})+(?!\d))/g, (m, offset, str) => {
      const dot = str.indexOf('.');
      return dot !== -1 && offset > dot ? m : m;
    });
  };

  const computedUnitValue = (rowIdx: number): string => {
    if (rowIdx === activeUnitIdx) return formatExpressionDisplay(unitInput);
    const num = Number.parseFloat(unitInput);
    if (!Number.isFinite(num)) return '0';
    const defs = UNIT_DEFS[unitCategory];
    const fromDef = defs.find((d) => d.id === selectedUnits[activeUnitIdx]) || defs[0];
    const toDef = defs.find((d) => d.id === selectedUnits[rowIdx]) || defs[0];
    const converted =
      unitCategory === 'Temperature'
        ? convertTemperature(num, fromDef.id, toDef.id)
        : (num * fromDef.factor) / toDef.factor;
    return formatNumberPretty(converted);
  };

  const filteredCurrencies = useMemo(() => {
    const q = fxSearch.trim().toLowerCase();
    const list = q
      ? CURRENCIES.filter(
          (c) => c.code.toLowerCase().includes(q) || c.name.toLowerCase().includes(q)
        )
      : CURRENCIES;
    return list;
  }, [fxSearch]);

  const groupedCurrencies = useMemo(() => {
    const map = new Map<string, CurrencyMeta[]>();
    const sorted = [...filteredCurrencies].sort((a, b) => a.code.localeCompare(b.code));
    for (const c of sorted) {
      const letter = c.code[0];
      if (!map.has(letter)) map.set(letter, []);
      map.get(letter)!.push(c);
    }
    return [...map.entries()];
  }, [filteredCurrencies]);

  // --- Shared keypad for Currency & Unit Converters ---
  const renderConverterKeypad = (target: 'fx' | 'unit') => (
    <div className="grid grid-cols-4 gap-3 px-4 pb-5 pt-2 select-none">
      <div className="col-span-3 grid grid-cols-3 gap-3">
        {['7', '8', '9', '4', '5', '6', '1', '2', '3', '00', '0', '.'].map((k) => (
          <button
            key={k}
            type="button"
            onClick={() => handlePadDigit(k, target)}
            className="h-[68px] rounded-full bg-[#262626] hover:bg-[#333333] active:scale-95 transition text-white text-[28px] font-medium flex items-center justify-center cursor-pointer tabular-nums"
          >
            {k}
          </button>
        ))}
      </div>
      <div className="col-span-1 flex flex-col gap-3">
        <button
          type="button"
          onClick={() => handlePadDigit('AC', target)}
          className="flex-1 rounded-full bg-[#616161] hover:bg-[#707070] active:scale-95 transition text-white text-[22px] font-medium flex items-center justify-center cursor-pointer"
        >
          AC
        </button>
        <button
          type="button"
          onClick={() => handlePadDigit('DEL', target)}
          aria-label="Backspace"
          className="flex-1 rounded-full bg-[#616161] hover:bg-[#707070] active:scale-95 transition text-white flex items-center justify-center cursor-pointer"
        >
          <Delete className="w-7 h-7" />
        </button>
      </div>
    </div>
  );

  // --- CURRENCY CONVERTER ---
  if (view === 'currency') {
    return (
      <div className="fixed inset-0 z-50 bg-black text-white flex flex-col max-w-md mx-auto">
        <header className="flex items-center justify-between px-4 pt-4 pb-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setView('standard')}
              aria-label="Back"
              className="w-11 h-11 rounded-full bg-[#1C1C1C] flex items-center justify-center cursor-pointer active:scale-95 transition shrink-0"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <h1 className="text-[19px] font-bold truncate">Online Currency Converter</h1>
          </div>
          <button
            type="button"
            onClick={fetchRates}
            aria-label="Refresh rates"
            className="w-11 h-11 rounded-full bg-[#1C1C1C] flex items-center justify-center cursor-pointer active:scale-95 transition shrink-0"
          >
            <RefreshCw className={`w-5 h-5 ${fxLoading ? 'animate-spin text-[#FF9500]' : ''}`} />
          </button>
        </header>

        <div className="px-4 pt-2 divide-y divide-white/10">
          {selectedCurrencies.map((code, idx) => {
            const meta = CURRENCIES.find((c) => c.code === code) || {
              code,
              name: code,
              flagCode: code.slice(0, 2),
            };
            const active = idx === activeFxIdx;
            return (
              <div
                key={`${code}-${idx}`}
                onClick={() => setActiveFxIdx(idx)}
                className="flex items-center justify-between gap-3 py-4 cursor-pointer"
              >
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setFxSearch('');
                    setFxPickerIdx(idx);
                  }}
                  className="flex items-center gap-3 cursor-pointer"
                >
                  <span className="text-3xl leading-none">{flagEmoji(meta.flagCode)}</span>
                  <span className="text-lg font-bold flex items-center gap-1">
                    {code}
                    {code === 'BDT' && <MapPin className="w-4 h-4 text-white/60" />}
                    <ChevronDown className="w-4 h-4 text-white/50" />
                  </span>
                </button>
                <span
                  className={`text-[26px] font-medium tabular-nums truncate max-w-[52%] text-right ${
                    active ? 'text-white pr-1 border-r-2 border-[#FF9500]' : 'text-white/55'
                  }`}
                >
                  {computedFxValue(idx)}
                </span>
              </div>
            );
          })}
        </div>

        <div className="mt-auto">
          <div className="text-center text-[11px] text-white/45 pb-2">
            Live Exchange Rates ·{' '}
            {fxUpdatedAt ? `Updated on ${fxUpdatedAt}` : fxLoading ? 'Updating…' : 'Cached offline'}
          </div>
          {renderConverterKeypad('fx')}
        </div>

        {fxPickerIdx !== null && (
          <div className="fixed inset-0 z-[60] bg-black/75 flex flex-col justify-end">
            <div className="bg-[#1C1C1C] rounded-t-3xl max-h-[85vh] flex flex-col overflow-hidden">
              <div className="w-10 h-1 rounded-full bg-white/25 mx-auto mt-2.5" />
              <div className="flex items-center justify-between px-5 py-3">
                <h2 className="text-lg font-bold">Change Currency</h2>
                <button
                  type="button"
                  onClick={() => setFxPickerIdx(null)}
                  className="w-9 h-9 rounded-full flex items-center justify-center cursor-pointer"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <div className="relative flex-1 min-h-0 flex">
                <div ref={fxListRef} className="flex-1 overflow-y-auto px-5 pb-20 space-y-4">
                  {!fxSearch && (
                    <div>
                      <div className="text-xs text-white/50 mb-2">Commonly Used</div>
                      {COMMON_CURRENCY_CODES.map((code) => {
                        const meta = CURRENCIES.find((c) => c.code === code)!;
                        return (
                          <button
                            key={`common-${code}`}
                            type="button"
                            onClick={() => {
                              setSelectedCurrencies((prev) => {
                                const next: [string, string, string] = [...prev] as [
                                  string,
                                  string,
                                  string,
                                ];
                                next[fxPickerIdx] = code;
                                return next;
                              });
                              setFxPickerIdx(null);
                            }}
                            className="w-full flex items-center gap-3 py-2.5 text-left hover:bg-white/5 rounded-xl px-1 cursor-pointer"
                          >
                            <span className="text-2xl">{flagEmoji(meta.flagCode)}</span>
                            <span className="text-sm font-semibold">{meta.name}</span>
                            <span className="text-xs text-white/45">{meta.code}</span>
                            {code === 'BDT' && <MapPin className="w-3.5 h-3.5 text-white/50" />}
                          </button>
                        );
                      })}
                    </div>
                  )}
                  {groupedCurrencies.map(([letter, items]) => (
                    <div key={letter} id={`fx-sec-${letter}`}>
                      <div className="text-xs font-bold text-white/50 mb-1.5">{letter}</div>
                      {items.map((meta) => (
                        <button
                          key={meta.code}
                          type="button"
                          onClick={() => {
                            setSelectedCurrencies((prev) => {
                              const next: [string, string, string] = [...prev] as [
                                string,
                                string,
                                string,
                              ];
                              next[fxPickerIdx] = meta.code;
                              return next;
                            });
                            setFxPickerIdx(null);
                          }}
                          className="w-full flex items-center gap-3 py-2.5 text-left hover:bg-white/5 rounded-xl px-1 cursor-pointer"
                        >
                          <span className="text-2xl">{flagEmoji(meta.flagCode)}</span>
                          <span className="text-sm font-semibold">{meta.name}</span>
                          <span className="text-xs text-white/45">{meta.code}</span>
                        </button>
                      ))}
                    </div>
                  ))}
                </div>
                <div className="w-6 flex flex-col items-center justify-center text-[9px] text-white/50 py-2 gap-0.5 select-none">
                  {groupedCurrencies.map(([letter]) => (
                    <button
                      key={letter}
                      type="button"
                      onClick={() => {
                        document
                          .getElementById(`fx-sec-${letter}`)
                          ?.scrollIntoView({ behavior: 'smooth', block: 'start' });
                      }}
                      className="hover:text-[#FF9500] cursor-pointer leading-none"
                    >
                      {letter}
                    </button>
                  ))}
                </div>
              </div>
              <div className="p-3 border-t border-white/10 bg-[#1C1C1C]">
                <div className="flex items-center gap-2 bg-[#2C2C2C] rounded-full px-4 py-2.5">
                  <Search className="w-4 h-4 text-white/50 shrink-0" />
                  <input
                    value={fxSearch}
                    onChange={(e) => setFxSearch(e.target.value)}
                    placeholder="Search currency or country/region"
                    className="w-full bg-transparent text-sm text-white placeholder-white/45 focus:outline-none"
                  />
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  }

  // --- UNIT CONVERTER ---
  if (view === 'unit') {
    const defs = UNIT_DEFS[unitCategory];
    return (
      <div className="fixed inset-0 z-50 bg-black text-white flex flex-col max-w-md mx-auto">
        <header className="flex items-center gap-3 px-4 pt-4 pb-2">
          <button
            type="button"
            onClick={() => setView('standard')}
            aria-label="Back"
            className="w-11 h-11 rounded-full bg-[#1C1C1C] flex items-center justify-center cursor-pointer active:scale-95 transition shrink-0"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-[20px] font-bold">Unit Converter</h1>
        </header>

        <div className="flex items-center gap-5 px-4 pt-2 pb-1 overflow-x-auto no-scrollbar">
          {UNIT_CATEGORIES.map((cat) => {
            const active = cat === unitCategory;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => switchUnitCategory(cat)}
                className={`text-[15px] font-bold pb-2 border-b-2 transition whitespace-nowrap shrink-0 cursor-pointer ${
                  active ? 'text-white border-[#FF9500]' : 'text-[#FF9500] border-transparent'
                }`}
              >
                {cat}
              </button>
            );
          })}
        </div>

        <div className="px-4 pt-3 divide-y divide-white/10">
          {selectedUnits.map((uid, idx) => {
            const def = defs.find((d) => d.id === uid) || defs[0];
            const active = idx === activeUnitIdx;
            return (
              <div
                key={`${uid}-${idx}`}
                onClick={() => setActiveUnitIdx(idx)}
                className="flex items-center justify-between gap-2 py-4 cursor-pointer"
              >
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setUnitPickerIdx(idx);
                  }}
                  className="flex items-center gap-2 text-left cursor-pointer shrink-0"
                >
                  <span className="text-[16px] font-bold">{def.label}</span>
                  <span className="text-[14px] font-semibold text-white/80">{def.symbol}</span>
                  <span className="text-xs text-white/45">⌄</span>
                </button>
                <span
                  className={`text-[24px] font-medium tabular-nums truncate text-right ${
                    active ? 'text-white pr-1 border-r-2 border-[#FF9500]' : 'text-white/50'
                  }`}
                >
                  {computedUnitValue(idx)}
                </span>
              </div>
            );
          })}
        </div>

        <div className="mt-auto">{renderConverterKeypad('unit')}</div>

        {unitPickerIdx !== null && (
          <div className="fixed inset-0 z-[60] bg-black/75 flex flex-col justify-end">
            <div className="bg-[#1C1C1C] rounded-t-3xl max-h-[60vh] flex flex-col overflow-hidden">
              <div className="w-10 h-1 rounded-full bg-white/25 mx-auto mt-2.5" />
              <div className="flex items-center justify-between px-5 py-3">
                <h2 className="text-lg font-bold">Select {unitCategory} Unit</h2>
                <button
                  type="button"
                  onClick={() => setUnitPickerIdx(null)}
                  className="w-9 h-9 rounded-full flex items-center justify-center cursor-pointer"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <div className="overflow-y-auto px-4 pb-6 divide-y divide-white/10">
                {defs.map((d) => (
                  <button
                    key={d.id}
                    type="button"
                    onClick={() => {
                      setSelectedUnits((prev) => {
                        const next: [string, string, string] = [...prev] as [
                          string,
                          string,
                          string,
                        ];
                        next[unitPickerIdx] = d.id;
                        return next;
                      });
                      setUnitPickerIdx(null);
                    }}
                    className="w-full flex items-center justify-between py-3.5 px-2 text-left hover:bg-white/5 cursor-pointer"
                  >
                    <span className="text-sm font-semibold">{d.label}</span>
                    <span className="text-xs text-[#FF9500] font-bold">{d.symbol}</span>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    );
  }

  // --- STANDARD / SCIENTIFIC / HISTORY ---
  const isSci = view === 'scientific';
  const isHist = view === 'history';

  return (
    <div className="fixed inset-0 z-50 bg-black text-white flex flex-col max-w-md mx-auto select-none">
      {/* Top Bar */}
      <div className="flex items-center justify-between px-4 pt-4 pb-1">
        <button
          type="button"
          onClick={onClose}
          aria-label="Back"
          className="w-10 h-10 rounded-full bg-[#1E1E1E] flex items-center justify-center cursor-pointer active:scale-95 transition"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>

        <div className="relative flex items-center bg-[#1E1E1E] rounded-full px-1 py-0.5">
          <button
            type="button"
            onClick={() => setView(isHist ? 'standard' : 'history')}
            aria-label="History"
            className={`w-10 h-10 rounded-full flex items-center justify-center cursor-pointer transition ${
              isHist ? 'text-[#FF9500]' : 'text-white'
            }`}
          >
            <Clock className="w-5 h-5" />
          </button>
          <button
            type="button"
            onClick={() => setMenuOpen((v) => !v)}
            aria-label="More options"
            className="w-10 h-10 rounded-full flex items-center justify-center cursor-pointer text-white"
          >
            <MoreVertical className="w-5 h-5" />
          </button>

          {menuOpen && (
            <div className="absolute right-0 top-12 w-56 rounded-2xl bg-[#242424] border border-white/10 shadow-2xl py-1.5 z-50">
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  setView('currency');
                }}
                className="w-full px-4 py-2.5 text-left text-sm font-medium hover:bg-white/10 cursor-pointer"
              >
                Online Currency Converter
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  setView('unit');
                }}
                className="w-full px-4 py-2.5 text-left text-sm font-medium hover:bg-white/10 cursor-pointer"
              >
                Unit Converter
              </button>
              <button
                type="button"
                onClick={() => {
                  setMenuOpen(false);
                  setView(isSci ? 'standard' : 'scientific');
                }}
                className="w-full px-4 py-2.5 text-left text-sm font-medium hover:bg-white/10 cursor-pointer"
              >
                {isSci ? 'Standard Calculator' : 'Scientific Calculator'}
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Display Area */}
      <div
        className="flex-1 min-h-[120px] px-5 flex flex-col justify-end items-end pb-4 overflow-hidden"
        onClick={() => setMenuOpen(false)}
      >
        {isSci && (
          <div className="w-full text-left text-xs font-semibold text-white/50 mb-auto pt-4">
            {useDeg ? 'DEG' : 'RAD'}
          </div>
        )}
        <div className="w-full flex items-center justify-end overflow-x-auto no-scrollbar">
          <span className="text-[44px] sm:text-[52px] font-normal tracking-tight tabular-nums whitespace-nowrap">
            {expr ? formatExpressionDisplay(expr) : ''}
          </span>
          <span className="inline-block w-[2.5px] h-11 bg-[#FF9500] ml-0.5 rounded-full animate-pulse" />
        </div>
        {liveResult && expr !== liveResult.replace(/,/g, '') && (
          <div className="text-2xl text-white/50 tabular-nums mt-1">{liveResult}</div>
        )}
      </div>

      {/* History Panel View (exact screenshot layout) */}
      {isHist ? (
        <div className="px-4 pb-5 flex gap-3 h-[58%]">
          <div className="flex-1 flex flex-col min-w-0">
            <div className="flex-1 overflow-y-auto divide-y divide-white/10 pr-2">
              {history.length === 0 ? (
                <div className="h-full flex items-center justify-center text-sm text-white/40">
                  {isBangla ? 'কোনো হিসাবের হিস্ট্রি নেই' : 'No history yet'}
                </div>
              ) : (
                history.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      setExpr(item.result.replace(/,/g, ''));
                      setView('standard');
                    }}
                    className="w-full text-left py-3 cursor-pointer hover:bg-white/5 rounded-xl px-1"
                  >
                    <div className="text-sm text-white/65 tabular-nums truncate">{item.expr}</div>
                    <div className="text-xl font-bold text-white tabular-nums truncate">
                      {item.result}
                    </div>
                  </button>
                ))
              )}
            </div>
            <div className="flex items-center justify-between pt-3 px-2">
              <button
                type="button"
                onClick={() => setView('standard')}
                className="w-12 h-12 rounded-full bg-[#262626] flex items-center justify-center cursor-pointer active:scale-95 transition"
              >
                <ArrowLeft className="w-5 h-5" />
              </button>
              <button
                type="button"
                onClick={() => setHistory([])}
                className="w-12 h-12 rounded-full bg-[#262626] flex items-center justify-center cursor-pointer active:scale-95 transition text-white/80 hover:text-rose-400"
              >
                <Trash2 className="w-5 h-5" />
              </button>
            </div>
          </div>

          <div className="w-[74px] flex flex-col justify-between gap-2 shrink-0">
            <button
              type="button"
              onClick={handleBackspace}
              className="flex-1 rounded-full bg-[#616161] flex items-center justify-center cursor-pointer active:scale-95 transition"
            >
              <Delete className="w-6 h-6" />
            </button>
            {['÷', '×', '−', '+'].map((op) => (
              <button
                key={op}
                type="button"
                onClick={() => {
                  appendToken(op);
                  setView('standard');
                }}
                className="flex-1 rounded-full bg-[#616161] text-[28px] flex items-center justify-center cursor-pointer active:scale-95 transition"
              >
                {op}
              </button>
            ))}
            <button
              type="button"
              onClick={handleEquals}
              className="flex-1 rounded-full bg-[#FF9500] text-[30px] flex items-center justify-center cursor-pointer active:scale-95 transition"
            >
              =
            </button>
          </div>
        </div>
      ) : (
        /* Keypad View (Standard or Scientific) */
        <div className="px-4 pb-5 space-y-2.5">
          {isSci && (
            <div className="space-y-2.5 pb-0.5">
              {/* Row 1: INV, DEG, x!, (, ) */}
              <div className="grid grid-cols-5 gap-2.5">
                <button
                  type="button"
                  onClick={() => setInvMode((v) => !v)}
                  className={`h-[44px] rounded-full text-sm font-semibold cursor-pointer active:scale-95 transition ${
                    invMode ? 'bg-[#FF9500]/25 text-[#FF9500]' : 'bg-[#262626] text-white'
                  }`}
                >
                  INV
                </button>
                <button
                  type="button"
                  onClick={() => setUseDeg((v) => !v)}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-sm font-semibold cursor-pointer active:scale-95 transition"
                >
                  {useDeg ? 'RAD' : 'DEG'}
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('!')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  x!
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('(')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  (
                </button>
                <button
                  type="button"
                  onClick={() => appendToken(')')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  )
                </button>
              </div>
              {/* Row 2: sin, cos, tan, log, ln */}
              <div className="grid grid-cols-5 gap-2.5">
                {[
                  { label: invMode ? 'sin⁻¹' : 'sin', token: invMode ? 'asin(' : 'sin(' },
                  { label: invMode ? 'cos⁻¹' : 'cos', token: invMode ? 'acos(' : 'cos(' },
                  { label: invMode ? 'tan⁻¹' : 'tan', token: invMode ? 'atan(' : 'tan(' },
                  { label: invMode ? '10ˣ' : 'log', token: invMode ? '10^' : 'log(' },
                  { label: invMode ? 'eˣ' : 'ln', token: invMode ? 'e^' : 'ln(' },
                ].map((b) => (
                  <button
                    key={b.label}
                    type="button"
                    onClick={() => appendToken(b.token)}
                    className="h-[44px] rounded-full bg-[#262626] text-white text-sm font-medium cursor-pointer active:scale-95 transition"
                  >
                    {b.label}
                  </button>
                ))}
              </div>
              {/* Row 3: x², xʸ, π, e, √ */}
              <div className="grid grid-cols-5 gap-2.5">
                <button
                  type="button"
                  onClick={() => appendToken(invMode ? '^3' : '^2')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  {invMode ? 'x³' : 'x²'}
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('^')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  xʸ
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('π')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  π
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('e')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  e
                </button>
                <button
                  type="button"
                  onClick={() => appendToken('√(')}
                  className="h-[44px] rounded-full bg-[#262626] text-white text-base font-medium cursor-pointer active:scale-95 transition"
                >
                  √
                </button>
              </div>
            </div>
          )}

          {/* Main 4x5 Grid */}
          <div className="grid grid-cols-4 gap-3">
            {[
              { label: 'AC', bg: 'bg-[#616161]', size: isSci ? 'text-xl' : 'text-[24px]', onClick: handleClear },
              { label: '%', bg: 'bg-[#616161]', size: isSci ? 'text-xl' : 'text-[26px]', onClick: () => appendToken('%') },
              { label: 'DEL', bg: 'bg-[#616161]', size: '', onClick: handleBackspace },
              { label: '÷', bg: 'bg-[#616161]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('÷') },

              { label: '7', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('7') },
              { label: '8', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('8') },
              { label: '9', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('9') },
              { label: '×', bg: 'bg-[#616161]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('×') },

              { label: '4', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('4') },
              { label: '5', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('5') },
              { label: '6', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('6') },
              { label: '−', bg: 'bg-[#616161]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('−') },

              { label: '1', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('1') },
              { label: '2', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('2') },
              { label: '3', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('3') },
              { label: '+', bg: 'bg-[#616161]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('+') },

              {
                label: 'SCI',
                bg: 'bg-[#262626]',
                size: '',
                onClick: () => setView(isSci ? 'standard' : 'scientific'),
              },
              { label: '0', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[30px]', onClick: () => appendToken('0') },
              { label: '.', bg: 'bg-[#262626]', size: isSci ? 'text-2xl' : 'text-[32px]', onClick: () => appendToken('.') },
              { label: '=', bg: 'bg-[#FF9500]', size: isSci ? 'text-2xl' : 'text-[32px]', onClick: handleEquals },
            ].map((btn) => (
              <button
                key={btn.label}
                type="button"
                onClick={btn.onClick}
                className={`${isSci ? 'h-[54px]' : 'h-[74px]'} rounded-full ${btn.bg} hover:brightness-110 active:scale-95 transition text-white font-normal flex items-center justify-center cursor-pointer tabular-nums ${btn.size}`}
              >
                {btn.label === 'DEL' ? (
                  <Delete className={isSci ? 'w-5 h-5' : 'w-7 h-7'} />
                ) : btn.label === 'SCI' ? (
                  <span className="border-2 border-white/85 rounded-lg px-1.5 py-0.5 text-[10px] leading-tight font-bold tracking-tight">
                    {isSci ? (
                      <span className="block">
                        + −
                        <br />× ÷
                      </span>
                    ) : (
                      <span className="block">
                        √ π
                        <br />e =
                      </span>
                    )}
                  </span>
                ) : (
                  btn.label
                )}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
