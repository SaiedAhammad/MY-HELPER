import React, { useMemo, useState } from 'react';
import { Download, Plus, Trash2, Wallet } from 'lucide-react';

interface BudgetEntry {
  id: string;
  type: 'income' | 'expense';
  amount: number;
  category: string;
  note: string;
  date: string;
}

const EXPENSE_KEY = 'myhelper_expense_tracker_v1';
const BUDGET_KEY = 'myhelper_monthly_budget_v1';
const CATEGORIES = ['Food', 'Transport', 'Bills', 'Shopping', 'Health', 'Salary', 'Other'];

function loadEntries(): BudgetEntry[] {
  try {
    const raw = localStorage.getItem(EXPENSE_KEY);
    return raw ? (JSON.parse(raw) as BudgetEntry[]) : [];
  } catch {
    return [];
  }
}

interface ExpenseTrackerPanelProps {
  isBangla: boolean;
  onShowToast: (msg: string) => void;
}

export const ExpenseTrackerPanel: React.FC<ExpenseTrackerPanelProps> = ({
  isBangla,
  onShowToast,
}) => {
  const [entries, setEntries] = useState<BudgetEntry[]>(() => loadEntries());
  const [monthlyBudget, setMonthlyBudget] = useState<number>(() => {
    try {
      return Number(localStorage.getItem(BUDGET_KEY)) || 15000;
    } catch {
      return 15000;
    }
  });
  const [type, setType] = useState<'expense' | 'income'>('expense');
  const [amount, setAmount] = useState('');
  const [category, setCategory] = useState('Food');
  const [note, setNote] = useState('');

  const { income, expense, byCategory } = useMemo(() => {
    let inc = 0;
    let exp = 0;
    const catMap: Record<string, number> = {};
    for (const e of entries) {
      if (e.type === 'income') inc += e.amount;
      else {
        exp += e.amount;
        catMap[e.category] = (catMap[e.category] || 0) + e.amount;
      }
    }
    const sorted = Object.entries(catMap).sort((a, b) => b[1] - a[1]);
    return { income: inc, expense: exp, byCategory: sorted };
  }, [entries]);

  const balance = income - expense;
  const pct = monthlyBudget > 0 ? Math.min(100, Math.round((expense / monthlyBudget) * 100)) : 0;

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const num = Number(amount);
    if (!Number.isFinite(num) || num <= 0) {
      onShowToast(isBangla ? 'সঠিক টাকার পরিমাণ দিন।' : 'Enter a valid amount.');
      return;
    }
    const next: BudgetEntry[] = [
      {
        id: `tx_${Date.now()}`,
        type,
        amount: num,
        category,
        note: note.trim(),
        date: new Date().toISOString().slice(0, 10),
      },
      ...entries,
    ];
    setEntries(next);
    localStorage.setItem(EXPENSE_KEY, JSON.stringify(next));
    setAmount('');
    setNote('');
    onShowToast(isBangla ? 'হিসাব যোগ হয়েছে!' : 'Entry added!');
  };

  const handleExportCsv = () => {
    const rows = ['Date,Type,Category,Amount,Note', ...entries.map((e) => `${e.date},${e.type},${e.category},${e.amount},"${e.note.replace(/"/g, '""')}"`)];
    const blob = new Blob([rows.join('\n')], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `MyHelper-Budget-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
  };

  return (
    <div className="space-y-4">
      {/* Summary Grid */}
      <div className="grid grid-cols-3 gap-2.5">
        <div className="rounded-2xl app-card border p-3.5 text-center">
          <div className="text-[11px] app-muted">{isBangla ? 'আয়' : 'Income'}</div>
          <div className="mt-1 text-base font-extrabold text-emerald-500 tabular-nums">
            ৳{income.toLocaleString()}
          </div>
        </div>
        <div className="rounded-2xl app-card border p-3.5 text-center">
          <div className="text-[11px] app-muted">{isBangla ? 'ব্যয়' : 'Expense'}</div>
          <div className="mt-1 text-base font-extrabold text-rose-500 tabular-nums">
            ৳{expense.toLocaleString()}
          </div>
        </div>
        <div className="rounded-2xl app-card border p-3.5 text-center">
          <div className="text-[11px] app-muted">{isBangla ? 'অবশিষ্ট' : 'Balance'}</div>
          <div className="mt-1 text-base font-extrabold tabular-nums">
            ৳{balance.toLocaleString()}
          </div>
        </div>
      </div>

      {/* Budget Progress */}
      <div className="rounded-3xl app-card border p-4 space-y-2.5">
        <div className="flex items-center justify-between text-xs">
          <span className="font-bold flex items-center gap-1.5">
            <Wallet className="w-4 h-4 app-accent-text" />
            {isBangla ? 'মাসিক বাজেট' : 'Monthly Budget'}
          </span>
          <input
            type="number"
            value={monthlyBudget}
            onChange={(e) => {
              const v = Math.max(0, Number(e.target.value) || 0);
              setMonthlyBudget(v);
              localStorage.setItem(BUDGET_KEY, String(v));
            }}
            className="w-28 min-h-[34px] px-2.5 rounded-lg app-surface-bg border border-[var(--app-border)] text-right text-xs font-bold tabular-nums"
          />
        </div>
        <div className="h-2.5 rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
          <div
            className={`h-full transition-all ${pct >= 90 ? 'bg-rose-500' : 'bg-[#147D83] dark:bg-[#7FF0E8]'}`}
            style={{ width: `${pct}%` }}
          />
        </div>
        <div className="text-[11px] app-muted tabular-nums text-right">{pct}% used</div>
      </div>

      {/* Add Entry */}
      <form onSubmit={handleAdd} className="rounded-3xl app-card border p-4 space-y-3">
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => setType('expense')}
            className={`min-h-[40px] rounded-xl text-xs font-bold cursor-pointer ${
              type === 'expense' ? 'bg-rose-500 text-white' : 'app-surface-bg border border-[var(--app-border)] app-muted'
            }`}
          >
            {isBangla ? 'খরচ (-)' : 'Expense (-)'}
          </button>
          <button
            type="button"
            onClick={() => setType('income')}
            className={`min-h-[40px] rounded-xl text-xs font-bold cursor-pointer ${
              type === 'income' ? 'bg-emerald-500 text-white' : 'app-surface-bg border border-[var(--app-border)] app-muted'
            }`}
          >
            {isBangla ? 'আয় (+)' : 'Income (+)'}
          </button>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
          <input
            type="number"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            placeholder={isBangla ? 'টাকার পরিমাণ' : 'Amount'}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm tabular-nums"
          />
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value)}
            className="min-h-[44px] px-3 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
          >
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder={isBangla ? 'বিবরণ (ঐচ্ছিক)' : 'Note (optional)'}
            className="min-h-[44px] px-3.5 rounded-xl app-surface-bg border border-[var(--app-border)] text-sm"
          />
        </div>
        <button
          type="submit"
          className="w-full min-h-[46px] rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center justify-center gap-1.5 cursor-pointer helper-press"
        >
          <Plus className="w-4 h-4" />
          <span>{isBangla ? 'যোগ করুন' : 'Add Entry'}</span>
        </button>
      </form>

      {/* Category Bars */}
      {byCategory.length > 0 && (
        <div className="rounded-3xl app-card border p-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-xs font-extrabold">{isBangla ? 'খাত অনুযায়ী খরচ' : 'Expenses by Category'}</span>
            <button
              type="button"
              onClick={handleExportCsv}
              className="min-h-[32px] px-2.5 rounded-lg app-accent-soft text-[11px] font-bold inline-flex items-center gap-1 cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" /> CSV
            </button>
          </div>
          {byCategory.map(([cat, amt]) => {
            const w = expense > 0 ? Math.max(4, Math.round((amt / expense) * 100)) : 0;
            return (
              <div key={cat} className="space-y-1">
                <div className="flex justify-between text-xs tabular-nums">
                  <span>{cat}</span>
                  <span className="font-bold">৳{amt.toLocaleString()} ({w}%)</span>
                </div>
                <div className="h-2 rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
                  <div className="h-full bg-[#147D83] dark:bg-[#7FF0E8]" style={{ width: `${w}%` }} />
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* History */}
      <div className="space-y-2">
        {entries.map((entry) => (
          <div key={entry.id} className="rounded-2xl app-card border p-3.5 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="text-sm font-bold truncate">{entry.note || entry.category}</div>
              <div className="text-[11px] app-muted">
                {entry.category} · {entry.date}
              </div>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              <span className={`text-sm font-extrabold tabular-nums ${entry.type === 'income' ? 'text-emerald-500' : 'text-rose-500'}`}>
                {entry.type === 'income' ? '+' : '-'}৳{entry.amount.toLocaleString()}
              </span>
              <button
                type="button"
                onClick={() => {
                  const next = entries.filter((x) => x.id !== entry.id);
                  setEntries(next);
                  localStorage.setItem(EXPENSE_KEY, JSON.stringify(next));
                }}
                className="w-8 h-8 rounded-lg text-rose-500 flex items-center justify-center cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
