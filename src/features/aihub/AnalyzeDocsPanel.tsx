import React, { useRef, useState } from 'react';
import {
  CheckSquare,
  Copy,
  FileSpreadsheet,
  FileText,
  Loader2,
  Send,
  Sparkles,
  Table2,
  Trash2,
  Upload,
} from 'lucide-react';
import { StringResources } from '../../i18n/strings';
import { formatBytes } from '../../utils/format';
import { fileToBase64 } from '../../utils/pcmAudio';

interface AnalyzeDocsPanelProps {
  strings: StringResources;
  onShowToast: (msg: string) => void;
}

interface StructuredExtraction {
  documentTitle?: string;
  documentType?: string;
  summary?: string;
  keyMetrics?: Array<{ label: string; value: string }>;
  entities?: string[];
  actionItems?: string[];
  tablesOrRecords?: Array<{ section: string; details: string }>;
}

interface QaTurn {
  role: 'user' | 'assistant';
  text: string;
}

export const AnalyzeDocsPanel: React.FC<AnalyzeDocsPanelProps> = ({
  strings,
  onShowToast,
}) => {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<{ name: string; mimeType: string; size: number; base64: string } | null>(null);
  const [mode, setMode] = useState<'summary' | 'extract' | 'qa'>('summary');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [summaryText, setSummaryText] = useState('');
  const [structured, setStructured] = useState<StructuredExtraction | null>(null);
  const [rawJson, setRawJson] = useState('');
  const [qaInput, setQaInput] = useState('');
  const [qaHistory, setQaHistory] = useState<QaTurn[]>([]);

  const handleFileSelected = async (chosen: File | undefined | null) => {
    if (!chosen) return;
    setError(null);
    const ext = chosen.name.split('.').pop()?.toLowerCase() || '';
    if (!['pdf', 'docx', 'xlsx', 'pptx'].includes(ext)) {
      setError(strings.aiDocUnsupportedFile);
      return;
    }
    if (chosen.size > 45 * 1024 * 1024) {
      setError('File size must be 45 MB or smaller.');
      return;
    }
    try {
      const base64 = await fileToBase64(chosen);
      setFile({
        name: chosen.name,
        mimeType: chosen.type || '',
        size: chosen.size,
        base64,
      });
      setSummaryText('');
      setStructured(null);
      setRawJson('');
      setQaHistory([]);
    } catch {
      setError('Could not read the selected file.');
    }
  };

  const runAnalysis = async (
    targetMode: 'summary' | 'extract' | 'qa',
    customQuestion?: string
  ) => {
    if (!file) {
      setError(strings.aiDocSelectFirst);
      return;
    }
    const questionText = (customQuestion ?? qaInput).trim();
    if (targetMode === 'qa' && !questionText) return;

    setLoading(true);
    setError(null);
    setMode(targetMode);

    if (targetMode === 'qa') {
      setQaInput('');
    }

    try {
      const res = await fetch('/api/ai/analyze-doc', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fileName: file.name,
          mimeType: file.mimeType,
          data: file.base64,
          mode: targetMode,
          question: questionText || undefined,
          history: targetMode === 'qa' ? qaHistory : undefined,
        }),
      });
      const payload = (await res.json()) as {
        error?: string;
        answer?: string;
        structured?: StructuredExtraction;
        rawText?: string;
      };
      if (!res.ok) {
        throw new Error(payload?.error || `Request failed (${res.status})`);
      }

      if (targetMode === 'summary') {
        setSummaryText(payload.answer || '');
      } else if (targetMode === 'extract') {
        setStructured(payload.structured || null);
        setRawJson(payload.rawText || '');
      } else {
        setQaHistory((prev) => [
          ...prev,
          { role: 'user', text: questionText },
          { role: 'assistant', text: payload.answer || '' },
        ]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Document analysis failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
        <div className="flex items-center gap-3">
          <div className="w-11 h-11 rounded-2xl app-accent-soft flex items-center justify-center shrink-0">
            <FileText className="w-5 h-5 app-accent-text" />
          </div>
          <div className="min-w-0">
            <h2 className="text-base sm:text-lg font-extrabold">{strings.aiAnalyzeDocsTitle}</h2>
            <p className="text-xs app-muted">{strings.aiAnalyzeDocsDesc}</p>
          </div>
        </div>

        <input
          ref={fileInputRef}
          type="file"
          accept=".pdf,.docx,.xlsx,.pptx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.openxmlformats-officedocument.presentationml.presentation"
          className="hidden"
          onChange={(e) => {
            handleFileSelected(e.target.files?.[0]);
            e.target.value = '';
          }}
        />

        <div
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            handleFileSelected(e.dataTransfer.files?.[0]);
          }}
          onClick={() => fileInputRef.current?.click()}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              fileInputRef.current?.click();
            }
          }}
          className="rounded-2xl border-2 border-dashed border-[var(--app-border)] hover:border-[#147D83] dark:hover:border-[#7FF0E8] p-5 text-center cursor-pointer transition-colors"
        >
          <Upload className="w-7 h-7 mx-auto app-accent-text" />
          <p className="mt-2 text-sm font-bold">
            {file ? file.name : strings.aiDocDropPrompt}
          </p>
          <p className="mt-1 text-xs app-muted">
            {file
              ? `${formatBytes(file.size)} · ${strings.aiDocClickReplace}`
              : strings.aiDocFormatsHint}
          </p>
        </div>

        {file && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={loading}
              onClick={() => runAnalysis('summary')}
              className={`min-h-[42px] px-4 rounded-2xl text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press disabled:opacity-60 ${
                mode === 'summary'
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black shadow-md'
                  : 'app-accent-soft'
              }`}
            >
              <Sparkles className="w-3.5 h-3.5" />
              <span>{strings.aiDocSummarizeBtn}</span>
            </button>

            <button
              type="button"
              disabled={loading}
              onClick={() => runAnalysis('extract')}
              className={`min-h-[42px] px-4 rounded-2xl text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press disabled:opacity-60 ${
                mode === 'extract'
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black shadow-md'
                  : 'app-accent-soft'
              }`}
            >
              <Table2 className="w-3.5 h-3.5" />
              <span>{strings.aiDocExtractBtn}</span>
            </button>

            <button
              type="button"
              disabled={loading}
              onClick={() => setMode('qa')}
              className={`min-h-[42px] px-4 rounded-2xl text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press disabled:opacity-60 ${
                mode === 'qa'
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black shadow-md'
                  : 'app-accent-soft'
              }`}
            >
              <FileSpreadsheet className="w-3.5 h-3.5" />
              <span>{strings.aiDocQaBtn}</span>
            </button>

            <button
              type="button"
              onClick={() => {
                setFile(null);
                setSummaryText('');
                setStructured(null);
                setRawJson('');
                setQaHistory([]);
                setError(null);
              }}
              className="min-h-[42px] px-3 rounded-2xl border border-[var(--app-border)] text-xs font-semibold app-muted hover:text-rose-500 flex items-center gap-1 cursor-pointer helper-press ml-auto"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>{strings.clear}</span>
            </button>
          </div>
        )}

        {error && (
          <div className="rounded-2xl bg-rose-500/10 border border-rose-500/30 px-4 py-3 text-xs sm:text-sm font-medium text-rose-500">
            {error}
          </div>
        )}
      </div>

      {loading && (
        <div className="rounded-3xl app-card border p-6 soft-3d-card flex items-center justify-center gap-3 text-sm font-semibold app-muted">
          <Loader2 className="w-5 h-5 animate-spin app-accent-text" />
          <span>{strings.aiDocAnalyzing}</span>
        </div>
      )}

      {!loading && mode === 'summary' && summaryText && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h3 className="text-sm font-extrabold">{strings.aiDocSummaryTitle}</h3>
            <button
              type="button"
              onClick={() => {
                navigator.clipboard.writeText(summaryText).catch(() => undefined);
                onShowToast(strings.aiCopiedNotice);
              }}
              className="px-3 py-1.5 rounded-xl app-accent-soft text-xs font-bold flex items-center gap-1.5 cursor-pointer"
            >
              <Copy className="w-3.5 h-3.5" />
              <span>{strings.aiCopyBtn}</span>
            </button>
          </div>
          <div className="text-sm leading-relaxed whitespace-pre-wrap">{summaryText}</div>
        </div>
      )}

      {!loading && mode === 'extract' && structured && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div>
              <h3 className="text-base font-extrabold">
                {structured.documentTitle || file?.name}
              </h3>
              {structured.documentType && (
                <p className="text-xs font-semibold app-accent-text">{structured.documentType}</p>
              )}
            </div>
            {rawJson && (
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard.writeText(rawJson).catch(() => undefined);
                  onShowToast(strings.aiCopiedNotice);
                }}
                className="px-3 py-1.5 rounded-xl app-accent-soft text-xs font-bold flex items-center gap-1.5 cursor-pointer"
              >
                <Copy className="w-3.5 h-3.5" />
                <span>JSON</span>
              </button>
            )}
          </div>

          {structured.summary && (
            <p className="text-sm leading-relaxed app-muted">{structured.summary}</p>
          )}

          {Array.isArray(structured.keyMetrics) && structured.keyMetrics.length > 0 && (
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wide app-muted mb-2">
                {strings.aiDocKeyMetrics}
              </h4>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {structured.keyMetrics.map((m, idx) => (
                  <div
                    key={`${m.label}-${idx}`}
                    className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3"
                  >
                    <p className="text-[11px] font-semibold app-muted">{m.label}</p>
                    <p className="mt-0.5 text-sm font-bold">{m.value}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {Array.isArray(structured.tablesOrRecords) && structured.tablesOrRecords.length > 0 && (
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wide app-muted mb-2">
                {strings.aiDocExtractedRecords}
              </h4>
              <div className="space-y-2">
                {structured.tablesOrRecords.map((rec, idx) => (
                  <div
                    key={`${rec.section}-${idx}`}
                    className="rounded-2xl app-surface-bg border border-[var(--app-border)] p-3"
                  >
                    <p className="text-xs font-bold app-accent-text">{rec.section}</p>
                    <p className="mt-1 text-xs sm:text-sm leading-relaxed whitespace-pre-wrap">
                      {rec.details}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {Array.isArray(structured.actionItems) && structured.actionItems.length > 0 && (
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wide app-muted mb-2">
                {strings.aiDocActionItems}
              </h4>
              <ul className="space-y-1.5">
                {structured.actionItems.map((item, idx) => (
                  <li key={idx} className="flex items-start gap-2 text-xs sm:text-sm">
                    <CheckSquare className="w-4 h-4 app-accent-text shrink-0 mt-0.5" />
                    <span>{item}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {Array.isArray(structured.entities) && structured.entities.length > 0 && (
            <div>
              <h4 className="text-xs font-bold uppercase tracking-wide app-muted mb-2">
                {strings.aiDocEntities}
              </h4>
              <p className="text-xs sm:text-sm app-muted leading-relaxed">
                {structured.entities.join(' · ')}
              </p>
            </div>
          )}
        </div>
      )}

      {file && mode === 'qa' && (
        <div className="rounded-3xl app-card border p-5 soft-3d-card space-y-4">
          <div className="flex flex-wrap gap-2">
            {[
              strings.aiDocSampleQ1,
              strings.aiDocSampleQ2,
              strings.aiDocSampleQ3,
            ].map((sample) => (
              <button
                key={sample}
                type="button"
                disabled={loading}
                onClick={() => runAnalysis('qa', sample)}
                className="px-3 py-1.5 rounded-xl border border-[var(--app-border)] text-xs font-medium hover:border-[#147D83] dark:hover:border-[#7FF0E8] cursor-pointer"
              >
                {sample}
              </button>
            ))}
          </div>

          {qaHistory.length > 0 && (
            <div className="space-y-3 max-h-[380px] overflow-y-auto pr-1">
              {qaHistory.map((turn, idx) => (
                <div
                  key={idx}
                  className={`rounded-2xl p-3.5 text-sm leading-relaxed whitespace-pre-wrap ${
                    turn.role === 'user'
                      ? 'app-accent-soft font-semibold ml-6'
                      : 'app-surface-bg border border-[var(--app-border)] mr-6'
                  }`}
                >
                  {turn.text}
                </div>
              ))}
            </div>
          )}

          <form
            onSubmit={(e) => {
              e.preventDefault();
              runAnalysis('qa');
            }}
            className="flex items-center gap-2"
          >
            <input
              type="text"
              value={qaInput}
              onChange={(e) => setQaInput(e.target.value)}
              placeholder={strings.aiDocAskPlaceholder}
              className="flex-1 min-w-0 min-h-[46px] px-4 rounded-2xl app-surface-bg border border-[var(--app-border)] text-sm"
            />
            <button
              type="submit"
              disabled={loading || !qaInput.trim()}
              className="min-h-[46px] px-4 rounded-2xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-black text-xs font-bold flex items-center gap-1.5 cursor-pointer helper-press disabled:opacity-50"
            >
              <Send className="w-4 h-4" />
              <span>{strings.aiAskBtn}</span>
            </button>
          </form>
        </div>
      )}
    </div>
  );
};
