import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlignLeft,
  Archive,
  ArchiveRestore,
  Bell,
  Bold,
  Brush,
  Check,
  CheckSquare,
  Copy,
  Image as ImageIcon,
  Italic,
  LayoutGrid,
  List,
  Lock,
  Menu,
  Mic,
  MoreVertical,
  Palette,
  Pin,
  PinOff,
  Plus,
  RotateCcw,
  Search,
  Square,
  StickyNote,
  Tag,
  Trash2,
  Unlock,
  X,
} from 'lucide-react';
import { NoteChecklistItem, NoteColorId, NotebookNote } from '../../types/app';
import { StringResources } from '../../i18n/strings';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { DrawingModal } from './DrawingModal';
import {
  getNoteExtras,
  hasWebVaultPin,
  loadAllNoteExtras,
  saveAllNoteExtras,
  setWebVaultPin,
  verifyWebVaultPin,
  WebNoteExtras,
} from './noteExtrasStore';

type NoteFilterTab = 'notes' | 'pinned' | 'checklists' | 'archive' | 'trash' | 'locked';

const WEB_HIGHLIGHTS = ['', '#FEF08A', '#BBF7D0', '#FBCFE8', '#BAE6FD'];
const WEB_TEXT_COLORS = ['', '#0284C7', '#059669', '#DC2626', '#7C3AED', '#D97706'];

interface NoteColorStyle {
  id: NoteColorId;
  label: string;
  swatchLight: string;
  swatchDark: string;
  cardClass: string;
}

const NOTE_COLORS: NoteColorStyle[] = [
  {
    id: 'default',
    label: 'Default',
    swatchLight: '#FFFFFF',
    swatchDark: '#1E2749',
    cardClass: 'app-card border-[var(--app-border)]',
  },
  {
    id: 'coral',
    label: 'Coral',
    swatchLight: '#FAAFA8',
    swatchDark: '#77172E',
    cardClass: 'bg-[#FDE7E4] dark:bg-[#5E1627] border-[#F4B4AC] dark:border-[#8C2B42]',
  },
  {
    id: 'peach',
    label: 'Peach',
    swatchLight: '#F39F76',
    swatchDark: '#692B17',
    cardClass: 'bg-[#FCEAD9] dark:bg-[#5A2616] border-[#F3C5A2] dark:border-[#883E28]',
  },
  {
    id: 'sand',
    label: 'Sand',
    swatchLight: '#FFF8B8',
    swatchDark: '#634E16',
    cardClass: 'bg-[#FFF7D1] dark:bg-[#524113] border-[#EEDB8B] dark:border-[#7B6422]',
  },
  {
    id: 'mint',
    label: 'Mint',
    swatchLight: '#E2F6D3',
    swatchDark: '#1D4B34',
    cardClass: 'bg-[#E6F6DB] dark:bg-[#19422E] border-[#C1E4AC] dark:border-[#2C684B]',
  },
  {
    id: 'sage',
    label: 'Sage',
    swatchLight: '#B4DDD3',
    swatchDark: '#0D4A42',
    cardClass: 'bg-[#D9F2EC] dark:bg-[#0E423B] border-[#A7DDD1] dark:border-[#1E6A60]',
  },
  {
    id: 'fog',
    label: 'Fog',
    swatchLight: '#D4E4ED',
    swatchDark: '#1E3A5F',
    cardClass: 'bg-[#DFECF4] dark:bg-[#1B3354] border-[#B6D0DF] dark:border-[#2F5282]',
  },
  {
    id: 'storm',
    label: 'Storm',
    swatchLight: '#AECCDC',
    swatchDark: '#232B52',
    cardClass: 'bg-[#E3EAFA] dark:bg-[#222B54] border-[#BCCBE8] dark:border-[#394880]',
  },
  {
    id: 'dusk',
    label: 'Dusk',
    swatchLight: '#D3BFDB',
    swatchDark: '#3B245B',
    cardClass: 'bg-[#EFE4FA] dark:bg-[#372254] border-[#D5BEEB] dark:border-[#583984]',
  },
  {
    id: 'blossom',
    label: 'Blossom',
    swatchLight: '#F6E2DD',
    swatchDark: '#5B2245',
    cardClass: 'bg-[#FCE3F0] dark:bg-[#521F3F] border-[#F0BBD7] dark:border-[#7B3360]',
  },
  {
    id: 'clay',
    label: 'Clay',
    swatchLight: '#E9E3D4',
    swatchDark: '#3C3530',
    cardClass: 'bg-[#EFEAE1] dark:bg-[#36302B] border-[#D5CCBC] dark:border-[#574D45]',
  },
];

function getColorStyle(colorId: NoteColorId): NoteColorStyle {
  return NOTE_COLORS.find((c) => c.id === colorId) || NOTE_COLORS[0];
}

function makeNoteId(prefix = 'note'): string {
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function makeItemId(): string {
  return `item_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
}

function formatEditedTime(timestamp: number): string {
  try {
    return new Intl.DateTimeFormat(undefined, {
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(timestamp));
  } catch {
    return '';
  }
}

function noteToPlainText(note: NotebookNote): string {
  const parts: string[] = [];
  if (note.title.trim()) parts.push(note.title.trim());
  if (note.isChecklist) {
    for (const item of note.items) {
      if (item.text.trim()) {
        parts.push(`${item.checked ? '[x]' : '[ ]'} ${item.text.trim()}`);
      }
    }
  } else if (note.content.trim()) {
    parts.push(note.content.trim());
  }
  return parts.join('\n\n');
}

function convertBodyToChecklist(body: string): NoteChecklistItem[] {
  const lines = body
    .split('\n')
    .map((l) => l.trim())
    .filter(Boolean);
  if (lines.length === 0) {
    return [{ id: makeItemId(), text: '', checked: false }];
  }
  return lines.slice(0, 80).map((line) => ({
    id: makeItemId(),
    text: line.slice(0, 500),
    checked: false,
  }));
}

function convertChecklistToBody(items: NoteChecklistItem[]): string {
  return items
    .map((item) => item.text.trim())
    .filter(Boolean)
    .join('\n');
}

interface NotebookScreenProps {
  strings: StringResources;
  notes: NotebookNote[];
  onSaveNote: (note: NotebookNote) => void;
  onDeleteNote: (id: string) => void;
  onOpenMenu: () => void;
  onShowToast: (msg: string) => void;
}

export const NotebookScreen: React.FC<NotebookScreenProps> = ({
  strings,
  notes,
  onSaveNote,
  onDeleteNote,
  onOpenMenu,
  onShowToast,
}) => {
  // Search, filter & view mode
  const [searchQuery, setSearchQuery] = useState('');
  const [activeFilter, setActiveFilter] = useState<NoteFilterTab>('notes');
  const [selectedLabel, setSelectedLabel] = useState<string | null>(null);
  const [viewMode, setViewMode] = useState<'grid' | 'list'>('grid');

  // Inline Google Keep-style quick composer state
  const [composerExpanded, setComposerExpanded] = useState(false);
  const [draftTitle, setDraftTitle] = useState('');
  const [draftContent, setDraftContent] = useState('');
  const [draftIsChecklist, setDraftIsChecklist] = useState(false);
  const [draftItems, setDraftItems] = useState<NoteChecklistItem[]>([]);
  const [draftColor, setDraftColor] = useState<NoteColorId>('default');
  const [draftPinned, setDraftPinned] = useState(false);
  const [draftLabels, setDraftLabels] = useState<string[]>([]);
  const [draftLabelInput, setDraftLabelInput] = useState('');
  const [draftPaletteOpen, setDraftPaletteOpen] = useState(false);
  const [draftLabelBoxOpen, setDraftLabelBoxOpen] = useState(false);
  const composerRef = useRef<HTMLDivElement | null>(null);
  const draftTitleRef = useRef<HTMLInputElement | null>(null);

  // Full note editor modal state
  const [editingNote, setEditingNote] = useState<NotebookNote | null>(null);
  const [editPaletteOpen, setEditPaletteOpen] = useState(false);
  const [editLabelInput, setEditLabelInput] = useState('');
  const [editLabelBoxOpen, setEditLabelBoxOpen] = useState(false);

  // Rich extras sidecar (images, audio, drawings, formatting, trash, reminder, lock)
  const [extrasMap, setExtrasMap] = useState<Record<string, WebNoteExtras>>(() => loadAllNoteExtras());
  const [formatBarOpen, setFormatBarOpen] = useState(false);
  const [moreMenuOpen, setMoreMenuOpen] = useState(false);
  const [drawingOpen, setDrawingOpen] = useState(false);
  const [reminderOpen, setReminderOpen] = useState(false);
  const [recording, setRecording] = useState(false);
  const [vaultUnlocked, setVaultUnlocked] = useState(false);
  const [pinDialogOpen, setPinDialogOpen] = useState(false);
  const [pinInput, setPinInput] = useState('');
  const [pinError, setPinError] = useState<string | null>(null);
  const pendingPinCbRef = useRef<(() => void) | null>(null);
  const mediaRecRef = useRef<MediaRecorder | null>(null);
  const imgInputRef = useRef<HTMLInputElement | null>(null);

  const updateNoteExtras = (noteId: string, updater: (prev: WebNoteExtras) => WebNoteExtras) => {
    setExtrasMap((prev) => {
      const current = getNoteExtras(prev, noteId);
      const next = { ...prev, [noteId]: updater(current) };
      saveAllNoteExtras(next);
      return next;
    });
  };

  // Delete confirm
  const [deleteTarget, setDeleteTarget] = useState<NotebookNote | null>(null);

  const resetComposer = () => {
    setComposerExpanded(false);
    setDraftTitle('');
    setDraftContent('');
    setDraftIsChecklist(false);
    setDraftItems([]);
    setDraftColor('default');
    setDraftPinned(false);
    setDraftLabels([]);
    setDraftLabelInput('');
    setDraftPaletteOpen(false);
    setDraftLabelBoxOpen(false);
  };

  const commitDraftAndClose = () => {
    const cleanTitle = draftTitle.trim().slice(0, 200);
    const cleanContent = draftContent.trim().slice(0, 20000);
    const cleanItems = draftItems
      .map((i) => ({ ...i, text: i.text.trim().slice(0, 500) }))
      .filter((i) => i.text.length > 0)
      .slice(0, 80);

    const hasContent =
      cleanTitle.length > 0 ||
      (draftIsChecklist ? cleanItems.length > 0 : cleanContent.length > 0);

    if (hasContent) {
      const now = Date.now();
      onSaveNote({
        id: makeNoteId(),
        title: cleanTitle,
        content: draftIsChecklist ? '' : cleanContent,
        isChecklist: draftIsChecklist,
        items: draftIsChecklist ? cleanItems : [],
        color: draftColor,
        pinned: draftPinned,
        archived: false,
        labels: draftLabels.slice(0, 10),
        createdAt: now,
        updatedAt: now,
      });
    }
    resetComposer();
  };

  // Click outside quick composer saves automatically like Google Keep
  useEffect(() => {
    if (!composerExpanded) return;
    const handlePointerDown = (e: MouseEvent) => {
      if (composerRef.current && !composerRef.current.contains(e.target as Node)) {
        commitDraftAndClose();
      }
    };
    document.addEventListener('mousedown', handlePointerDown);
    return () => document.removeEventListener('mousedown', handlePointerDown);
  });

  const openComposer = (asChecklist: boolean) => {
    setComposerExpanded(true);
    setDraftIsChecklist(asChecklist);
    if (asChecklist && draftItems.length === 0) {
      setDraftItems([{ id: makeItemId(), text: '', checked: false }]);
    }
    window.setTimeout(() => draftTitleRef.current?.focus(), 40);
  };

  const handleToggleDraftChecklistMode = () => {
    if (draftIsChecklist) {
      setDraftContent(convertChecklistToBody(draftItems));
      setDraftIsChecklist(false);
    } else {
      setDraftItems(convertBodyToChecklist(draftContent));
      setDraftIsChecklist(true);
    }
  };

  const handleAddDraftLabel = () => {
    const clean = draftLabelInput.trim().slice(0, 32);
    if (!clean || draftLabels.includes(clean) || draftLabels.length >= 10) return;
    setDraftLabels((prev) => [...prev, clean]);
    setDraftLabelInput('');
  };

  // Modal editor helpers
  const openEditModal = (note: NotebookNote) => {
    setEditingNote({
      ...note,
      items: note.items.map((item) => ({ ...item })),
      labels: [...note.labels],
    });
    setEditPaletteOpen(false);
    setEditLabelBoxOpen(false);
    setEditLabelInput('');
  };

  const saveAndCloseEditModal = () => {
    if (!editingNote) return;
    const cleanTitle = editingNote.title.trim().slice(0, 200);
    const cleanContent = editingNote.content.trim().slice(0, 20000);
    const cleanItems = editingNote.items
      .map((i) => ({ ...i, text: i.text.trim().slice(0, 500) }))
      .filter((i) => i.text.length > 0)
      .slice(0, 80);

    const hasContent =
      cleanTitle.length > 0 ||
      (editingNote.isChecklist ? cleanItems.length > 0 : cleanContent.length > 0);

    if (hasContent) {
      onSaveNote({
        ...editingNote,
        title: cleanTitle,
        content: editingNote.isChecklist ? '' : cleanContent,
        items: editingNote.isChecklist ? cleanItems : [],
        labels: editingNote.labels.slice(0, 10),
        updatedAt: Date.now(),
      });
    }
    setEditingNote(null);
  };

  useEffect(() => {
    if (!editingNote) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        saveAndCloseEditModal();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  const handleToggleCardChecklistItem = (
    e: React.MouseEvent,
    note: NotebookNote,
    itemId: string
  ) => {
    e.stopPropagation();
    const updatedItems = note.items.map((item) =>
      item.id === itemId ? { ...item, checked: !item.checked } : item
    );
    onSaveNote({
      ...note,
      items: updatedItems,
      updatedAt: Date.now(),
    });
  };

  const handleCopyNote = async (e: React.MouseEvent, note: NotebookNote) => {
    e.stopPropagation();
    const text = noteToPlainText(note);
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      onShowToast(strings.noteCopied);
    } catch {
      onShowToast(text.slice(0, 80));
    }
  };

  const handleTogglePin = (e: React.MouseEvent, note: NotebookNote) => {
    e.stopPropagation();
    onSaveNote({
      ...note,
      pinned: !note.pinned,
      archived: note.pinned ? note.archived : false,
      updatedAt: Date.now(),
    });
  };

  const handleToggleArchive = (e: React.MouseEvent, note: NotebookNote) => {
    e.stopPropagation();
    onSaveNote({
      ...note,
      archived: !note.archived,
      pinned: note.archived ? note.pinned : false,
      updatedAt: Date.now(),
    });
  };

  // All unique labels across active or all notes
  const allLabels = useMemo(() => {
    const set = new Set<string>();
    for (const n of notes) {
      for (const lbl of n.labels) set.add(lbl);
    }
    return Array.from(set).sort((a, b) => a.localeCompare(b));
  }, [notes]);

  const filteredNotes = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return notes
      .filter((note) => {
        const ex = getNoteExtras(extrasMap, note.id);
        const isTrashed = ex.trashedAt > 0;
        if (activeFilter === 'trash') {
          if (!isTrashed) return false;
        } else if (activeFilter === 'locked') {
          if (isTrashed || !ex.locked) return false;
        } else if (activeFilter === 'archive') {
          if (isTrashed || ex.locked || !note.archived) return false;
        } else {
          if (isTrashed || ex.locked || note.archived) return false;
          if (activeFilter === 'pinned' && !note.pinned) return false;
          if (activeFilter === 'checklists' && !note.isChecklist) return false;
        }
        if (selectedLabel && !note.labels.includes(selectedLabel)) return false;
        if (!q) return true;
        const inTitle = note.title.toLowerCase().includes(q);
        const inBody = note.content.toLowerCase().includes(q);
        const inItems = note.items.some((i) => i.text.toLowerCase().includes(q));
        const inLabels = note.labels.some((l) => l.toLowerCase().includes(q));
        return inTitle || inBody || inItems || inLabels;
      })
      .sort((a, b) => b.updatedAt - a.updatedAt);
  }, [activeFilter, extrasMap, notes, searchQuery, selectedLabel]);

  const pinnedNotes = useMemo(
    () => (activeFilter === 'notes' ? filteredNotes.filter((n) => n.pinned) : []),
    [activeFilter, filteredNotes]
  );

  const otherNotes = useMemo(
    () =>
      activeFilter === 'notes'
        ? filteredNotes.filter((n) => !n.pinned)
        : filteredNotes,
    [activeFilter, filteredNotes]
  );

  const draftColorStyle = getColorStyle(draftColor);
  const editColorStyle = editingNote ? getColorStyle(editingNote.color) : NOTE_COLORS[0];

  const renderNoteCard = (note: NotebookNote) => {
    const colorStyle = getColorStyle(note.color);
    const uncheckedItems = note.items.filter((i) => !i.checked);
    const checkedItems = note.items.filter((i) => i.checked);
    const previewUnchecked = uncheckedItems.slice(0, 6);
    const hiddenItemsCount = Math.max(0, uncheckedItems.length - previewUnchecked.length);

    return (
      <article
        key={note.id}
        onClick={() => openEditModal(note)}
        role="button"
        tabIndex={0}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            openEditModal(note);
          }
        }}
        className={`group relative rounded-2xl border p-4 transition-all duration-150 cursor-pointer soft-3d-card hover:shadow-xl flex flex-col justify-between text-left ${colorStyle.cardClass}`}
      >
        <div>
          <div className="flex items-start justify-between gap-2">
            {note.title ? (
              <h3 className="text-[15px] font-bold leading-snug break-words flex-1">
                {note.title}
              </h3>
            ) : (
              <span className="flex-1" />
            )}
            <button
              type="button"
              onClick={(e) => handleTogglePin(e, note)}
              aria-label={note.pinned ? strings.noteUnpin : strings.notePin}
              title={note.pinned ? strings.noteUnpin : strings.notePin}
              className={`w-8 h-8 -mt-1 -mr-1 rounded-xl flex items-center justify-center shrink-0 transition-opacity cursor-pointer helper-press ${
                note.pinned
                  ? 'app-accent-text opacity-100 bg-black/5 dark:bg-white/10'
                  : 'opacity-70 sm:opacity-0 sm:group-hover:opacity-100 hover:bg-black/6 dark:hover:bg-white/10'
              }`}
            >
              {note.pinned ? (
                <PinOff className="w-4 h-4" />
              ) : (
                <Pin className="w-4 h-4" />
              )}
            </button>
          </div>

          {note.isChecklist ? (
            <div className="mt-2 space-y-1.5">
              {previewUnchecked.map((item) => (
                <div
                  key={item.id}
                  onClick={(e) => handleToggleCardChecklistItem(e, note, item.id)}
                  className="flex items-start gap-2 py-0.5 text-[13px] leading-snug cursor-pointer"
                >
                  <Square className="w-4 h-4 mt-0.5 shrink-0 app-muted" />
                  <span className="break-words">{item.text}</span>
                </div>
              ))}
              {hiddenItemsCount > 0 && (
                <p className="text-[11px] app-muted pl-6">+{hiddenItemsCount} more</p>
              )}
              {checkedItems.length > 0 && (
                <div className="pt-1.5 mt-1.5 border-t border-black/8 dark:border-white/10 space-y-1">
                  {checkedItems.slice(0, 3).map((item) => (
                    <div
                      key={item.id}
                      onClick={(e) => handleToggleCardChecklistItem(e, note, item.id)}
                      className="flex items-start gap-2 py-0.5 text-[12px] app-muted line-through cursor-pointer"
                    >
                      <CheckSquare className="w-3.5 h-3.5 mt-0.5 shrink-0 app-accent-text" />
                      <span className="break-words">{item.text}</span>
                    </div>
                  ))}
                  {checkedItems.length > 3 && (
                    <p className="text-[11px] app-muted pl-5">
                      +{checkedItems.length - 3} {strings.noteCompletedCount}
                    </p>
                  )}
                </div>
              )}
            </div>
          ) : (
            note.content && (
              <p className="mt-1.5 text-[13px] leading-relaxed whitespace-pre-wrap break-words line-clamp-6 opacity-90">
                {note.content}
              </p>
            )
          )}

          {note.labels.length > 0 && (
            <div className="mt-3 flex flex-wrap gap-1.5">
              {note.labels.map((lbl) => (
                <span
                  key={lbl}
                  className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-black/6 dark:bg-white/10 text-[11px] font-semibold"
                >
                  <Tag className="w-2.5 h-2.5 opacity-70" />
                  {lbl}
                </span>
              ))}
            </div>
          )}
        </div>

        <div className="mt-3 pt-2 border-t border-black/6 dark:border-white/8 flex items-center justify-between gap-2">
          <span className="text-[10px] app-muted truncate">
            {formatEditedTime(note.updatedAt)}
          </span>
          <div className="flex items-center gap-1 sm:opacity-0 sm:group-hover:opacity-100 transition-opacity">
            <button
              type="button"
              onClick={(e) => handleCopyNote(e, note)}
              aria-label={strings.noteCopy}
              title={strings.noteCopy}
              className="w-7 h-7 rounded-lg flex items-center justify-center hover:bg-black/8 dark:hover:bg-white/12 cursor-pointer helper-press"
            >
              <Copy className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={(e) => handleToggleArchive(e, note)}
              aria-label={note.archived ? strings.noteUnarchive : strings.noteArchive}
              title={note.archived ? strings.noteUnarchive : strings.noteArchive}
              className="w-7 h-7 rounded-lg flex items-center justify-center hover:bg-black/8 dark:hover:bg-white/12 cursor-pointer helper-press"
            >
              {note.archived ? (
                <ArchiveRestore className="w-3.5 h-3.5" />
              ) : (
                <Archive className="w-3.5 h-3.5" />
              )}
            </button>
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                setDeleteTarget(note);
              }}
              aria-label={strings.deleteAction}
              title={strings.deleteAction}
              className="w-7 h-7 rounded-lg flex items-center justify-center text-rose-500 hover:bg-rose-500/12 cursor-pointer helper-press"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      </article>
    );
  };

  return (
    <div className="min-h-screen pb-32 px-4 sm:px-6 pt-5 max-w-4xl mx-auto animate-page-enter">
      {/* Header */}
      <header className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold tracking-tight flex items-center gap-2.5">
            <StickyNote className="w-7 h-7 app-accent-text shrink-0" />
            <span>{strings.notebookTitle}</span>
          </h1>
          <p className="mt-1 text-xs sm:text-sm app-muted">{strings.notebookSubtitle}</p>
        </div>
        <button
          type="button"
          onClick={onOpenMenu}
          aria-label={strings.menuTitle}
          className="w-11 h-11 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>

      {/* Google Keep Search + View Toggle */}
      <div className="mt-5 flex items-center gap-2.5">
        <div className="flex-1 h-12 rounded-2xl app-card border px-3.5 flex items-center gap-2.5 soft-3d-card">
          <Search className="w-4 h-4 app-muted shrink-0" />
          <input
            type="search"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={strings.noteSearchPlaceholder}
            aria-label={strings.noteSearchPlaceholder}
            className="flex-1 bg-transparent text-sm outline-none placeholder:text-[var(--app-muted)]"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => setSearchQuery('')}
              aria-label={strings.clear}
              className="w-7 h-7 rounded-lg flex items-center justify-center app-muted hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>
        <button
          type="button"
          onClick={() => setViewMode((m) => (m === 'grid' ? 'list' : 'grid'))}
          aria-label={viewMode === 'grid' ? strings.noteListView : strings.noteGridView}
          title={viewMode === 'grid' ? strings.noteListView : strings.noteGridView}
          className="w-12 h-12 rounded-2xl app-card border flex items-center justify-center soft-3d-card cursor-pointer helper-press shrink-0"
        >
          {viewMode === 'grid' ? (
            <List className="w-5 h-5" />
          ) : (
            <LayoutGrid className="w-5 h-5" />
          )}
        </button>
      </div>

      {/* Filter Tabs + Optional Label Filter */}
      <div className="mt-3 flex items-center gap-2 flex-wrap">
        {(
          [
            { id: 'notes', label: strings.noteTabNotes },
            { id: 'pinned', label: strings.noteTabPinned },
            { id: 'checklists', label: strings.noteTabChecklists },
            { id: 'archive', label: strings.noteTabArchive },
            { id: 'trash', label: strings.navHome === 'হোম' ? 'ট্র্যাশ' : 'Trash' },
            { id: 'locked', label: strings.navHome === 'হোম' ? 'লকড' : 'Locked' },
          ] as Array<{ id: NoteFilterTab; label: string }>
        ).map((tab) => {
          const active = activeFilter === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => {
                if (tab.id === 'locked' && !vaultUnlocked) {
                  pendingPinCbRef.current = () => {
                    setVaultUnlocked(true);
                    setActiveFilter('locked');
                  };
                  setPinInput('');
                  setPinError(null);
                  setPinDialogOpen(true);
                } else {
                  setActiveFilter(tab.id);
                }
              }}
              className={`min-h-[38px] px-3.5 rounded-xl text-xs font-bold transition-colors cursor-pointer helper-press ${
                active
                  ? 'bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-[#0C1230]'
                  : 'app-card border app-muted hover:text-[var(--app-text)]'
              }`}
            >
              {tab.label}
            </button>
          );
        })}

        {allLabels.length > 0 && (
          <select
            value={selectedLabel || ''}
            onChange={(e) => setSelectedLabel(e.target.value || null)}
            aria-label={strings.noteAllLabels}
            className="min-h-[38px] px-3 rounded-xl app-card border text-xs font-semibold outline-none cursor-pointer"
          >
            <option value="">{strings.noteAllLabels}</option>
            {allLabels.map((lbl) => (
              <option key={lbl} value={lbl}>
                #{lbl}
              </option>
            ))}
          </select>
        )}
      </div>

      {/* Google Keep Expandable "Take a note..." Quick Composer */}
      {activeFilter !== 'archive' && (
        <div ref={composerRef} className="mt-5 max-w-2xl mx-auto">
          {!composerExpanded ? (
            <div className="rounded-2xl app-card border soft-3d-card px-4 py-2.5 flex items-center gap-2">
              <button
                type="button"
                onClick={() => openComposer(false)}
                className="flex-1 text-left text-sm font-medium app-muted py-1.5 cursor-text"
              >
                {strings.noteTakePlaceholder}
              </button>
              <button
                type="button"
                onClick={() => openComposer(true)}
                aria-label={strings.noteNewChecklist}
                title={strings.noteNewChecklist}
                className="w-10 h-10 rounded-xl flex items-center justify-center app-muted hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer helper-press"
              >
                <CheckSquare className="w-5 h-5" />
              </button>
            </div>
          ) : (
            <div
              className={`rounded-2xl border p-4 soft-3d-card transition-colors ${draftColorStyle.cardClass}`}
            >
              <div className="flex items-center gap-2">
                <input
                  ref={draftTitleRef}
                  type="text"
                  value={draftTitle}
                  onChange={(e) => setDraftTitle(e.target.value)}
                  maxLength={200}
                  placeholder={strings.noteTitlePlaceholder}
                  className="flex-1 bg-transparent text-base font-bold outline-none placeholder:text-[var(--app-muted)]"
                />
                <button
                  type="button"
                  onClick={() => setDraftPinned((p) => !p)}
                  aria-label={draftPinned ? strings.noteUnpin : strings.notePin}
                  className={`w-9 h-9 rounded-xl flex items-center justify-center cursor-pointer helper-press ${
                    draftPinned
                      ? 'app-accent-text bg-black/6 dark:bg-white/12'
                      : 'app-muted hover:bg-black/6 dark:hover:bg-white/10'
                  }`}
                >
                  {draftPinned ? (
                    <PinOff className="w-4 h-4" />
                  ) : (
                    <Pin className="w-4 h-4" />
                  )}
                </button>
              </div>

              {draftIsChecklist ? (
                <div className="mt-3 space-y-2">
                  {draftItems.map((item, idx) => (
                    <div key={item.id} className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          setDraftItems((prev) =>
                            prev.map((x) =>
                              x.id === item.id ? { ...x, checked: !x.checked } : x
                            )
                          )
                        }
                        aria-label={strings.noteChecklistToggle}
                        className="w-6 h-6 flex items-center justify-center shrink-0 cursor-pointer"
                      >
                        {item.checked ? (
                          <CheckSquare className="w-4 h-4 app-accent-text" />
                        ) : (
                          <Square className="w-4 h-4 app-muted" />
                        )}
                      </button>
                      <input
                        type="text"
                        value={item.text}
                        onChange={(e) =>
                          setDraftItems((prev) =>
                            prev.map((x) =>
                              x.id === item.id ? { ...x, text: e.target.value } : x
                            )
                          )
                        }
                        onKeyDown={(e) => {
                          if (e.key === 'Enter') {
                            e.preventDefault();
                            const newItem: NoteChecklistItem = {
                              id: makeItemId(),
                              text: '',
                              checked: false,
                            };
                            setDraftItems((prev) => [
                              ...prev.slice(0, idx + 1),
                              newItem,
                              ...prev.slice(idx + 1),
                            ]);
                          }
                        }}
                        placeholder={strings.noteAddListItem}
                        className={`flex-1 bg-transparent text-sm outline-none ${
                          item.checked ? 'line-through app-muted' : ''
                        }`}
                      />
                      <button
                        type="button"
                        onClick={() =>
                          setDraftItems((prev) => prev.filter((x) => x.id !== item.id))
                        }
                        aria-label={strings.deleteAction}
                        className="w-7 h-7 rounded-lg flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}
                  <button
                    type="button"
                    onClick={() =>
                      setDraftItems((prev) => [
                        ...prev,
                        { id: makeItemId(), text: '', checked: false },
                      ])
                    }
                    className="inline-flex items-center gap-2 text-xs font-semibold app-muted hover:text-[var(--app-text)] py-1 cursor-pointer"
                  >
                    <Plus className="w-4 h-4" />
                    <span>{strings.noteAddListItem}</span>
                  </button>
                </div>
              ) : (
                <textarea
                  value={draftContent}
                  onChange={(e) => setDraftContent(e.target.value)}
                  rows={3}
                  placeholder={strings.noteBodyPlaceholder}
                  className="mt-2.5 w-full bg-transparent text-sm leading-relaxed outline-none resize-y placeholder:text-[var(--app-muted)]"
                />
              )}

              {draftLabels.length > 0 && (
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {draftLabels.map((lbl) => (
                    <span
                      key={lbl}
                      className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-black/8 dark:bg-white/12 text-[11px] font-semibold"
                    >
                      <span>{lbl}</span>
                      <button
                        type="button"
                        onClick={() =>
                          setDraftLabels((prev) => prev.filter((x) => x !== lbl))
                        }
                        aria-label={strings.deleteAction}
                        className="cursor-pointer"
                      >
                        <X className="w-3 h-3" />
                      </button>
                    </span>
                  ))}
                </div>
              )}

              {draftLabelBoxOpen && (
                <div className="mt-2.5 flex items-center gap-2">
                  <input
                    type="text"
                    value={draftLabelInput}
                    onChange={(e) => setDraftLabelInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        handleAddDraftLabel();
                      }
                    }}
                    placeholder={strings.noteLabelsPlaceholder}
                    maxLength={32}
                    className="flex-1 h-9 px-3 rounded-xl bg-black/5 dark:bg-white/8 text-xs outline-none"
                  />
                  <button
                    type="button"
                    onClick={handleAddDraftLabel}
                    className="h-9 px-3 rounded-xl app-accent-soft text-xs font-bold cursor-pointer"
                  >
                    {strings.noteAddLabel}
                  </button>
                </div>
              )}

              {draftPaletteOpen && (
                <div className="mt-3 flex flex-wrap gap-2 pt-2 border-t border-black/8 dark:border-white/10">
                  {NOTE_COLORS.map((c) => {
                    const selected = draftColor === c.id;
                    return (
                      <button
                        key={c.id}
                        type="button"
                        onClick={() => setDraftColor(c.id)}
                        aria-label={c.label}
                        title={c.label}
                        className={`w-7 h-7 rounded-full border-2 flex items-center justify-center cursor-pointer transition-transform hover:scale-110 ${
                          selected
                            ? 'border-[#147D83] dark:border-[#7FF0E8] scale-110'
                            : 'border-black/15 dark:border-white/25'
                        }`}
                        style={{ backgroundColor: c.swatchLight }}
                      >
                        {selected && <Check className="w-3.5 h-3.5 text-[#16224A]" />}
                      </button>
                    );
                  })}
                </div>
              )}

              <div className="mt-3 pt-2 border-t border-black/8 dark:border-white/10 flex items-center justify-between gap-2 flex-wrap">
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => setDraftPaletteOpen((v) => !v)}
                    aria-label={strings.noteColorLabel}
                    title={strings.noteColorLabel}
                    className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                  >
                    <Palette className="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    onClick={handleToggleDraftChecklistMode}
                    aria-label={
                      draftIsChecklist
                        ? strings.noteTextModeToggle
                        : strings.noteChecklistToggle
                    }
                    title={
                      draftIsChecklist
                        ? strings.noteTextModeToggle
                        : strings.noteChecklistToggle
                    }
                    className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                  >
                    {draftIsChecklist ? (
                      <AlignLeft className="w-4 h-4" />
                    ) : (
                      <CheckSquare className="w-4 h-4" />
                    )}
                  </button>
                  <button
                    type="button"
                    onClick={() => setDraftLabelBoxOpen((v) => !v)}
                    aria-label={strings.noteAddLabel}
                    title={strings.noteLabelsPlaceholder}
                    className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                  >
                    <Tag className="w-4 h-4" />
                  </button>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={resetComposer}
                    className="min-h-[36px] px-3 rounded-xl text-xs font-semibold app-muted hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
                  >
                    {strings.cancel}
                  </button>
                  <button
                    type="button"
                    onClick={commitDraftAndClose}
                    className="min-h-[36px] px-4 rounded-xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-[#0C1230] text-xs font-bold cursor-pointer helper-press"
                  >
                    {strings.noteCloseAndSave}
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Notes Grid / List Sections */}
      {filteredNotes.length === 0 ? (
        <div className="mt-12 text-center py-12 px-6 rounded-3xl app-card border soft-3d-card max-w-md mx-auto">
          <div className="w-14 h-14 mx-auto rounded-2xl app-accent-soft flex items-center justify-center">
            {activeFilter === 'archive' ? (
              <Archive className="w-7 h-7" />
            ) : (
              <StickyNote className="w-7 h-7" />
            )}
          </div>
          <h2 className="mt-4 text-base font-extrabold">
            {activeFilter === 'archive'
              ? strings.noteArchiveEmptyTitle
              : strings.noteEmptyTitle}
          </h2>
          <p className="mt-1.5 text-xs sm:text-sm app-muted">
            {activeFilter === 'archive'
              ? strings.noteArchiveEmptyBody
              : strings.noteEmptyBody}
          </p>
        </div>
      ) : (
        <div className="mt-6 space-y-7">
          {pinnedNotes.length > 0 && (
            <section>
              <h2 className="text-[11px] font-bold uppercase tracking-wider app-muted px-1 mb-2.5">
                {strings.notePinnedHeading}
              </h2>
              <div
                className={
                  viewMode === 'grid'
                    ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5 items-start'
                    : 'flex flex-col gap-3 max-w-2xl mx-auto'
                }
              >
                {pinnedNotes.map(renderNoteCard)}
              </div>
            </section>
          )}

          {otherNotes.length > 0 && (
            <section>
              {pinnedNotes.length > 0 && (
                <h2 className="text-[11px] font-bold uppercase tracking-wider app-muted px-1 mb-2.5">
                  {strings.noteOthersHeading}
                </h2>
              )}
              <div
                className={
                  viewMode === 'grid'
                    ? 'grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3.5 items-start'
                    : 'flex flex-col gap-3 max-w-2xl mx-auto'
                }
              >
                {otherNotes.map(renderNoteCard)}
              </div>
            </section>
          )}
        </div>
      )}

      {/* Full Google Keep Note Editor Modal */}
      {editingNote && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/65 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          onClick={saveAndCloseEditModal}
        >
          <div
            className={`w-full max-w-xl max-h-[88vh] overflow-y-auto rounded-3xl border p-5 soft-3d-card shadow-2xl ${editColorStyle.cardClass}`}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start gap-2">
              <input
                type="text"
                value={editingNote.title}
                onChange={(e) =>
                  setEditingNote((prev) =>
                    prev ? { ...prev, title: e.target.value } : null
                  )
                }
                maxLength={200}
                placeholder={strings.noteTitlePlaceholder}
                className="flex-1 bg-transparent text-lg font-extrabold outline-none placeholder:text-[var(--app-muted)]"
              />
              <button
                type="button"
                onClick={() =>
                  setEditingNote((prev) =>
                    prev
                      ? {
                          ...prev,
                          pinned: !prev.pinned,
                          archived: prev.pinned ? prev.archived : false,
                        }
                      : null
                  )
                }
                aria-label={editingNote.pinned ? strings.noteUnpin : strings.notePin}
                className={`w-10 h-10 rounded-xl flex items-center justify-center cursor-pointer helper-press ${
                  editingNote.pinned
                    ? 'app-accent-text bg-black/8 dark:bg-white/12'
                    : 'app-muted hover:bg-black/6 dark:hover:bg-white/10'
                }`}
              >
                {editingNote.pinned ? (
                  <PinOff className="w-5 h-5" />
                ) : (
                  <Pin className="w-5 h-5" />
                )}
              </button>
              <div className="relative">
                <button
                  type="button"
                  onClick={() => setMoreMenuOpen((v) => !v)}
                  aria-label="More options"
                  className="w-10 h-10 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <MoreVertical className="w-5 h-5" />
                </button>
                {moreMenuOpen && (() => {
                  const curEx = getNoteExtras(extrasMap, editingNote.id);
                  return (
                    <div className="absolute right-0 mt-1 w-48 rounded-2xl app-card border shadow-xl z-40 py-1.5 text-xs font-semibold">
                      <button
                        type="button"
                        onClick={() => {
                          setMoreMenuOpen(false);
                          setReminderOpen(true);
                        }}
                        className="w-full px-3.5 py-2 flex items-center gap-2 hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
                      >
                        <Bell className="w-3.5 h-3.5 text-amber-500" />
                        <span>{curEx.reminderAt > 0 ? 'Change reminder' : 'Set reminder'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setMoreMenuOpen(false);
                          if (curEx.locked) {
                            updateNoteExtras(editingNote.id, (p) => ({ ...p, locked: false }));
                            onShowToast('Note unlocked');
                          } else if (hasWebVaultPin()) {
                            updateNoteExtras(editingNote.id, (p) => ({ ...p, locked: true }));
                            setEditingNote((prev) => (prev ? { ...prev, pinned: false } : null));
                            onShowToast('Note locked in vault');
                          } else {
                            pendingPinCbRef.current = () => {
                              updateNoteExtras(editingNote.id, (p) => ({ ...p, locked: true }));
                              onShowToast('Note locked in vault');
                            };
                            setPinInput('');
                            setPinError(null);
                            setPinDialogOpen(true);
                          }
                        }}
                        className="w-full px-3.5 py-2 flex items-center gap-2 hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer"
                      >
                        {curEx.locked ? <Unlock className="w-3.5 h-3.5 text-purple-500" /> : <Lock className="w-3.5 h-3.5 text-purple-500" />}
                        <span>{curEx.locked ? 'Unlock note' : 'Lock with PIN'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setMoreMenuOpen(false);
                          if (curEx.trashedAt > 0) {
                            updateNoteExtras(editingNote.id, (p) => ({ ...p, trashedAt: 0 }));
                            onShowToast('Restored from Trash');
                          } else {
                            updateNoteExtras(editingNote.id, (p) => ({ ...p, trashedAt: Date.now() }));
                            onSaveNote({ ...editingNote, pinned: false, updatedAt: Date.now() });
                            setEditingNote(null);
                            onShowToast('Moved to Trash');
                          }
                        }}
                        className="w-full px-3.5 py-2 flex items-center gap-2 hover:bg-black/5 dark:hover:bg-white/10 cursor-pointer text-rose-500"
                      >
                        {curEx.trashedAt > 0 ? <RotateCcw className="w-3.5 h-3.5" /> : <Trash2 className="w-3.5 h-3.5" />}
                        <span>{curEx.trashedAt > 0 ? 'Restore note' : 'Move to Trash'}</span>
                      </button>
                    </div>
                  );
                })()}
              </div>
            </div>

            {/* Inline Image & Drawing Attachments */}
            {(() => {
              const curEx = getNoteExtras(extrasMap, editingNote.id);
              const media = [
                ...curEx.images.map((src) => ({ src, kind: 'img' as const })),
                ...curEx.drawings.map((src) => ({ src, kind: 'draw' as const })),
              ];
              return (
                <>
                  {media.length > 0 && (
                    <div className="mt-3 flex gap-2 overflow-x-auto pb-1">
                      {media.map((m, idx) => (
                        <div key={`${m.kind}_${idx}`} className="relative w-24 h-24 rounded-xl overflow-hidden border border-[var(--app-border)] shrink-0">
                          <img src={m.src} alt="" className="w-full h-full object-cover" />
                          <button
                            type="button"
                            onClick={() =>
                              updateNoteExtras(editingNote.id, (p) =>
                                m.kind === 'img'
                                  ? { ...p, images: p.images.filter((x) => x !== m.src) }
                                  : { ...p, drawings: p.drawings.filter((x) => x !== m.src) }
                              )
                            }
                            className="absolute top-1 right-1 w-5 h-5 rounded-full bg-black/70 text-white flex items-center justify-center cursor-pointer"
                          >
                            <X className="w-3 h-3" />
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                  {curEx.audioClips.map((clip, idx) => (
                    <div key={`aud_${idx}`} className="mt-2 flex items-center gap-2 rounded-xl bg-black/5 dark:bg-white/10 p-2">
                      <audio controls src={clip} className="h-8 flex-1" />
                      <button
                        type="button"
                        onClick={() =>
                          updateNoteExtras(editingNote.id, (p) => ({
                            ...p,
                            audioClips: p.audioClips.filter((_, i) => i !== idx),
                          }))
                        }
                        className="p-1 text-rose-500 cursor-pointer"
                      >
                        <X className="w-4 h-4" />
                      </button>
                    </div>
                  ))}
                  {curEx.reminderAt > 0 && (
                    <div className="mt-2 inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-amber-500/15 text-amber-600 dark:text-amber-300 text-[11px] font-semibold">
                      <Bell className="w-3 h-3" />
                      <span>{new Date(curEx.reminderAt).toLocaleString()}</span>
                      <button
                        type="button"
                        onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, reminderAt: 0 }))}
                        className="ml-1 cursor-pointer"
                      >
                        <X className="w-3 h-3" />
                      </button>
                    </div>
                  )}
                </>
              );
            })()}

            {editingNote.isChecklist ? (
              <div className="mt-4 space-y-2">
                {editingNote.items
                  .filter((i) => !i.checked)
                  .map((item) => (
                    <div key={item.id} className="flex items-center gap-2.5">
                      <button
                        type="button"
                        onClick={() =>
                          setEditingNote((prev) =>
                            prev
                              ? {
                                  ...prev,
                                  items: prev.items.map((x) =>
                                    x.id === item.id ? { ...x, checked: true } : x
                                  ),
                                }
                              : null
                          )
                        }
                        className="w-6 h-6 flex items-center justify-center shrink-0 cursor-pointer"
                      >
                        <Square className="w-4 h-4 app-muted" />
                      </button>
                      <input
                        type="text"
                        value={item.text}
                        onChange={(e) =>
                          setEditingNote((prev) =>
                            prev
                              ? {
                                  ...prev,
                                  items: prev.items.map((x) =>
                                    x.id === item.id ? { ...x, text: e.target.value } : x
                                  ),
                                }
                              : null
                          )
                        }
                        onKeyDown={(e) => {
                          if (e.key === 'Enter') {
                            e.preventDefault();
                            setEditingNote((prev) =>
                              prev
                                ? {
                                    ...prev,
                                    items: [
                                      ...prev.items,
                                      { id: makeItemId(), text: '', checked: false },
                                    ],
                                  }
                                : null
                            );
                          }
                        }}
                        placeholder={strings.noteAddListItem}
                        className="flex-1 bg-transparent text-sm outline-none"
                      />
                      <button
                        type="button"
                        onClick={() =>
                          setEditingNote((prev) =>
                            prev
                              ? {
                                  ...prev,
                                  items: prev.items.filter((x) => x.id !== item.id),
                                }
                              : null
                          )
                        }
                        className="w-7 h-7 rounded-lg flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}

                <button
                  type="button"
                  onClick={() =>
                    setEditingNote((prev) =>
                      prev
                        ? {
                            ...prev,
                            items: [
                              ...prev.items,
                              { id: makeItemId(), text: '', checked: false },
                            ],
                          }
                        : null
                    )
                  }
                  className="inline-flex items-center gap-2 text-xs font-semibold app-muted hover:text-[var(--app-text)] py-1 cursor-pointer"
                >
                  <Plus className="w-4 h-4" />
                  <span>{strings.noteAddListItem}</span>
                </button>

                {editingNote.items.some((i) => i.checked) && (
                  <div className="pt-3 mt-3 border-t border-black/8 dark:border-white/12 space-y-2">
                    <p className="text-xs font-semibold app-muted">
                      {editingNote.items.filter((i) => i.checked).length}{' '}
                      {strings.noteCompletedCount}
                    </p>
                    {editingNote.items
                      .filter((i) => i.checked)
                      .map((item) => (
                        <div key={item.id} className="flex items-center gap-2.5">
                          <button
                            type="button"
                            onClick={() =>
                              setEditingNote((prev) =>
                                prev
                                  ? {
                                      ...prev,
                                      items: prev.items.map((x) =>
                                        x.id === item.id ? { ...x, checked: false } : x
                                      ),
                                    }
                                  : null
                              )
                            }
                            className="w-6 h-6 flex items-center justify-center shrink-0 cursor-pointer"
                          >
                            <CheckSquare className="w-4 h-4 app-accent-text" />
                          </button>
                          <input
                            type="text"
                            value={item.text}
                            onChange={(e) =>
                              setEditingNote((prev) =>
                                prev
                                  ? {
                                      ...prev,
                                      items: prev.items.map((x) =>
                                        x.id === item.id ? { ...x, text: e.target.value } : x
                                      ),
                                    }
                                  : null
                              )
                            }
                            className="flex-1 bg-transparent text-sm line-through app-muted outline-none"
                          />
                          <button
                            type="button"
                            onClick={() =>
                              setEditingNote((prev) =>
                                prev
                                  ? {
                                      ...prev,
                                      items: prev.items.filter((x) => x.id !== item.id),
                                    }
                                  : null
                              )
                            }
                            className="w-7 h-7 rounded-lg flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                          >
                            <X className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))}
                  </div>
                )}
              </div>
            ) : (() => {
              const curEx = getNoteExtras(extrasMap, editingNote.id);
              return (
                <textarea
                  value={editingNote.content}
                  onChange={(e) =>
                    setEditingNote((prev) =>
                      prev ? { ...prev, content: e.target.value } : null
                    )
                  }
                  rows={7}
                  placeholder={strings.noteBodyPlaceholder}
                  style={{
                    color: curEx.textColor || undefined,
                    backgroundColor: curEx.highlightColor ? `${curEx.highlightColor}55` : undefined,
                    backgroundImage: curEx.ruled
                      ? 'repeating-linear-gradient(to bottom, transparent 0px, transparent 27px, rgba(148,163,184,0.35) 28px)'
                      : undefined,
                    lineHeight: curEx.ruled ? '28px' : undefined,
                  }}
                  className={`mt-3 w-full bg-transparent rounded-xl px-2 py-1 outline-none resize-y placeholder:text-[var(--app-muted)] ${
                    curEx.headingLevel === 1 ? 'text-xl' : curEx.headingLevel === 2 ? 'text-lg' : 'text-sm'
                  } ${curEx.bold ? 'font-bold' : ''} ${curEx.italic ? 'italic' : ''}`}
                />
              );
            })()}

            {editingNote.labels.length > 0 && (
              <div className="mt-3 flex flex-wrap gap-1.5">
                {editingNote.labels.map((lbl) => (
                  <span
                    key={lbl}
                    className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-black/8 dark:bg-white/12 text-[11px] font-semibold"
                  >
                    <span>{lbl}</span>
                    <button
                      type="button"
                      onClick={() =>
                        setEditingNote((prev) =>
                          prev
                            ? {
                                ...prev,
                                labels: prev.labels.filter((x) => x !== lbl),
                              }
                            : null
                        )
                      }
                      className="cursor-pointer"
                    >
                      <X className="w-3 h-3" />
                    </button>
                  </span>
                ))}
              </div>
            )}

            {editLabelBoxOpen && (
              <div className="mt-3 flex items-center gap-2">
                <input
                  type="text"
                  value={editLabelInput}
                  onChange={(e) => setEditLabelInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') {
                      e.preventDefault();
                      const clean = editLabelInput.trim().slice(0, 32);
                      if (
                        clean &&
                        !editingNote.labels.includes(clean) &&
                        editingNote.labels.length < 10
                      ) {
                        setEditingNote((prev) =>
                          prev ? { ...prev, labels: [...prev.labels, clean] } : null
                        );
                        setEditLabelInput('');
                      }
                    }
                  }}
                  placeholder={strings.noteLabelsPlaceholder}
                  maxLength={32}
                  className="flex-1 h-9 px-3 rounded-xl bg-black/6 dark:bg-white/10 text-xs outline-none"
                />
                <button
                  type="button"
                  onClick={() => {
                    const clean = editLabelInput.trim().slice(0, 32);
                    if (
                      clean &&
                      !editingNote.labels.includes(clean) &&
                      editingNote.labels.length < 10
                    ) {
                      setEditingNote((prev) =>
                        prev ? { ...prev, labels: [...prev.labels, clean] } : null
                      );
                      setEditLabelInput('');
                    }
                  }}
                  className="h-9 px-3 rounded-xl app-accent-soft text-xs font-bold cursor-pointer"
                >
                  {strings.noteAddLabel}
                </button>
              </div>
            )}

            {editPaletteOpen && (
              <div className="mt-3 flex flex-wrap gap-2 pt-3 border-t border-black/8 dark:border-white/12">
                {NOTE_COLORS.map((c) => {
                  const selected = editingNote.color === c.id;
                  return (
                    <button
                      key={c.id}
                      type="button"
                      onClick={() =>
                        setEditingNote((prev) =>
                          prev ? { ...prev, color: c.id } : null
                        )
                      }
                      aria-label={c.label}
                      title={c.label}
                      className={`w-7 h-7 rounded-full border-2 flex items-center justify-center cursor-pointer transition-transform hover:scale-110 ${
                        selected
                          ? 'border-[#147D83] dark:border-[#7FF0E8] scale-110'
                          : 'border-black/15 dark:border-white/25'
                      }`}
                      style={{ backgroundColor: c.swatchLight }}
                    >
                      {selected && <Check className="w-3.5 h-3.5 text-[#16224A]" />}
                    </button>
                  );
                })}
              </div>
            )}

            <p className="mt-3 text-[11px] app-muted text-right">
              {strings.noteEditedAt} {formatEditedTime(editingNote.updatedAt)}
            </p>

            <div className="mt-3 pt-3 border-t border-black/8 dark:border-white/12 flex items-center justify-between gap-2 flex-wrap">
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => setEditPaletteOpen((v) => !v)}
                  aria-label={strings.noteColorLabel}
                  title={strings.noteColorLabel}
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <Palette className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() =>
                    setEditingNote((prev) => {
                      if (!prev) return null;
                      if (prev.isChecklist) {
                        return {
                          ...prev,
                          isChecklist: false,
                          content: convertChecklistToBody(prev.items),
                        };
                      }
                      return {
                        ...prev,
                        isChecklist: true,
                        items: convertBodyToChecklist(prev.content),
                      };
                    })
                  }
                  aria-label={
                    editingNote.isChecklist
                      ? strings.noteTextModeToggle
                      : strings.noteChecklistToggle
                  }
                  title={
                    editingNote.isChecklist
                      ? strings.noteTextModeToggle
                      : strings.noteChecklistToggle
                  }
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  {editingNote.isChecklist ? (
                    <AlignLeft className="w-4 h-4" />
                  ) : (
                    <CheckSquare className="w-4 h-4" />
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => setEditLabelBoxOpen((v) => !v)}
                  aria-label={strings.noteAddLabel}
                  title={strings.noteLabelsPlaceholder}
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <Tag className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={(e) => handleCopyNote(e, editingNote)}
                  aria-label={strings.noteCopy}
                  title={strings.noteCopy}
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <Copy className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => {
                    const updated: NotebookNote = {
                      ...editingNote,
                      archived: !editingNote.archived,
                      pinned: editingNote.archived ? editingNote.pinned : false,
                      updatedAt: Date.now(),
                    };
                    onSaveNote(updated);
                    setEditingNote(null);
                  }}
                  aria-label={
                    editingNote.archived ? strings.noteUnarchive : strings.noteArchive
                  }
                  title={
                    editingNote.archived ? strings.noteUnarchive : strings.noteArchive
                  }
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  {editingNote.archived ? (
                    <ArchiveRestore className="w-4 h-4" />
                  ) : (
                    <Archive className="w-4 h-4" />
                  )}
                </button>
                <input
                  ref={imgInputRef}
                  type="file"
                  accept="image/*"
                  className="hidden"
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    if (!file || !editingNote) return;
                    const reader = new FileReader();
                    reader.onload = () => {
                      if (typeof reader.result === 'string') {
                        updateNoteExtras(editingNote.id, (p) => ({
                          ...p,
                          images: [...p.images, reader.result as string].slice(0, 6),
                        }));
                      }
                    };
                    reader.readAsDataURL(file);
                    e.target.value = '';
                  }}
                />
                <button
                  type="button"
                  onClick={() => imgInputRef.current?.click()}
                  title="Add Image"
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <ImageIcon className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={async () => {
                    if (recording && mediaRecRef.current) {
                      mediaRecRef.current.stop();
                      setRecording(false);
                      return;
                    }
                    try {
                      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
                      const mr = new MediaRecorder(stream);
                      const chunks: BlobPart[] = [];
                      mr.ondataavailable = (ev) => {
                        if (ev.data.size > 0) chunks.push(ev.data);
                      };
                      mr.onstop = () => {
                        stream.getTracks().forEach((t) => t.stop());
                        const blob = new Blob(chunks, { type: 'audio/webm' });
                        const reader = new FileReader();
                        reader.onload = () => {
                          if (typeof reader.result === 'string' && editingNote) {
                            updateNoteExtras(editingNote.id, (p) => ({
                              ...p,
                              audioClips: [...p.audioClips, reader.result as string].slice(0, 4),
                            }));
                          }
                        };
                        reader.readAsDataURL(blob);
                      };
                      mr.start();
                      mediaRecRef.current = mr;
                      setRecording(true);
                    } catch {
                      onShowToast('Microphone permission denied');
                    }
                  }}
                  title="Record Audio"
                  className={`w-9 h-9 rounded-xl flex items-center justify-center cursor-pointer ${
                    recording ? 'text-rose-500 bg-rose-500/15' : 'app-muted hover:bg-black/6 dark:hover:bg-white/10'
                  }`}
                >
                  <Mic className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => setDrawingOpen(true)}
                  title="Draw"
                  className="w-9 h-9 rounded-xl flex items-center justify-center app-muted hover:bg-black/6 dark:hover:bg-white/10 cursor-pointer"
                >
                  <Brush className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => setFormatBarOpen((v) => !v)}
                  title="Formatting & Ruled lines"
                  className={`w-9 h-9 rounded-xl flex items-center justify-center cursor-pointer ${
                    formatBarOpen ? 'app-accent-soft' : 'app-muted hover:bg-black/6 dark:hover:bg-white/10'
                  }`}
                >
                  <Bold className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => setDeleteTarget(editingNote)}
                  aria-label={strings.deleteAction}
                  title={strings.deleteAction}
                  className="w-9 h-9 rounded-xl flex items-center justify-center text-rose-500 hover:bg-rose-500/12 cursor-pointer"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>

              <button
                type="button"
                onClick={saveAndCloseEditModal}
                className="min-h-[40px] px-5 rounded-xl bg-[#147D83] dark:bg-[#7FF0E8] text-white dark:text-[#0C1230] text-xs font-bold cursor-pointer helper-press"
              >
                {strings.noteCloseAndSave}
              </button>
            </div>

            {formatBarOpen && (() => {
              const curEx = getNoteExtras(extrasMap, editingNote.id);
              return (
                <div className="mt-3 p-3 rounded-2xl bg-black/5 dark:bg-white/8 space-y-2">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, headingLevel: p.headingLevel === 1 ? 0 : 1 }))}
                      className={`px-2.5 py-1 rounded-lg text-xs font-extrabold cursor-pointer ${curEx.headingLevel === 1 ? 'bg-[#147D83] text-white' : 'border border-[var(--app-border)]'}`}
                    >
                      H1
                    </button>
                    <button
                      type="button"
                      onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, headingLevel: p.headingLevel === 2 ? 0 : 2 }))}
                      className={`px-2.5 py-1 rounded-lg text-xs font-bold cursor-pointer ${curEx.headingLevel === 2 ? 'bg-[#147D83] text-white' : 'border border-[var(--app-border)]'}`}
                    >
                      H2
                    </button>
                    <button
                      type="button"
                      onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, bold: !p.bold }))}
                      className={`p-1.5 rounded-lg cursor-pointer ${curEx.bold ? 'bg-[#147D83] text-white' : 'border border-[var(--app-border)]'}`}
                    >
                      <Bold className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, italic: !p.italic }))}
                      className={`p-1.5 rounded-lg cursor-pointer ${curEx.italic ? 'bg-[#147D83] text-white' : 'border border-[var(--app-border)]'}`}
                    >
                      <Italic className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, ruled: !p.ruled }))}
                      className={`px-2.5 py-1 rounded-lg text-xs font-semibold cursor-pointer ${curEx.ruled ? 'bg-[#147D83] text-white' : 'border border-[var(--app-border)]'}`}
                    >
                      Ruled
                    </button>
                  </div>
                  <div className="flex flex-wrap items-center gap-2 text-[11px] font-semibold">
                    <span>Highlight:</span>
                    {WEB_HIGHLIGHTS.map((hex) => (
                      <button
                        key={hex || 'none'}
                        type="button"
                        onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, highlightColor: hex }))}
                        style={{ backgroundColor: hex || '#FFFFFF' }}
                        className={`w-5 h-5 rounded-full border cursor-pointer ${curEx.highlightColor === hex ? 'border-[#147D83] ring-2 ring-[#147D83]/40' : 'border-gray-300'}`}
                      />
                    ))}
                    <span className="ml-2">Color:</span>
                    {WEB_TEXT_COLORS.map((hex) => (
                      <button
                        key={hex || 'def'}
                        type="button"
                        onClick={() => updateNoteExtras(editingNote.id, (p) => ({ ...p, textColor: hex }))}
                        style={{ backgroundColor: hex || '#334155' }}
                        className={`w-5 h-5 rounded-full border cursor-pointer ${curEx.textColor === hex ? 'border-[#147D83] ring-2 ring-[#147D83]/40' : 'border-gray-300'}`}
                      />
                    ))}
                  </div>
                </div>
              );
            })()}
          </div>
        </div>
      )}

      {drawingOpen && editingNote && (
        <DrawingModal
          onClose={() => setDrawingOpen(false)}
          onAttach={(dataUrl) => {
            updateNoteExtras(editingNote.id, (p) => ({ ...p, drawings: [...p.drawings, dataUrl].slice(0, 6) }));
            setDrawingOpen(false);
          }}
        />
      )}

      {reminderOpen && editingNote && (
        <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-xs rounded-3xl app-card border p-5 space-y-2.5 shadow-2xl">
            <h3 className="text-sm font-extrabold mb-2">Set Reminder</h3>
            {[
              { label: 'In 1 hour', ms: Date.now() + 3600_000 },
              { label: 'In 3 hours', ms: Date.now() + 3 * 3600_000 },
              {
                label: 'Tomorrow 9:00 AM',
                ms: (() => {
                  const d = new Date();
                  d.setDate(d.getDate() + 1);
                  d.setHours(9, 0, 0, 0);
                  return d.getTime();
                })(),
              },
            ].map((opt) => (
              <button
                key={opt.label}
                type="button"
                onClick={() => {
                  updateNoteExtras(editingNote.id, (p) => ({ ...p, reminderAt: opt.ms }));
                  onShowToast(`Reminder set: ${opt.label}`);
                  setReminderOpen(false);
                }}
                className="w-full py-2.5 rounded-xl bg-[#147D83] text-white text-xs font-bold cursor-pointer"
              >
                {opt.label}
              </button>
            ))}
            <button
              type="button"
              onClick={() => setReminderOpen(false)}
              className="w-full py-2 text-xs font-semibold app-muted cursor-pointer"
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      {pinDialogOpen && (
        <div className="fixed inset-0 z-50 bg-black/55 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-xs rounded-3xl app-card border p-5 space-y-3 shadow-2xl">
            <h3 className="text-sm font-extrabold">
              {hasWebVaultPin() ? 'Enter Notes PIN' : 'Create Notes PIN'}
            </h3>
            <input
              type="password"
              value={pinInput}
              onChange={(e) => {
                setPinInput(e.target.value.slice(0, 12));
                setPinError(null);
              }}
              placeholder="••••"
              className="w-full rounded-xl app-input border px-3 py-2 text-sm outline-none"
            />
            {pinError && <p className="text-[11px] text-rose-500">{pinError}</p>}
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPinDialogOpen(false)}
                className="px-3 py-2 text-xs font-semibold app-muted cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={async () => {
                  if (!hasWebVaultPin()) {
                    if (pinInput.trim().length < 4) {
                      setPinError('Enter at least 4 characters');
                      return;
                    }
                    await setWebVaultPin(pinInput);
                    setPinDialogOpen(false);
                    pendingPinCbRef.current?.();
                    pendingPinCbRef.current = null;
                  } else {
                    const ok = await verifyWebVaultPin(pinInput);
                    if (ok) {
                      setPinDialogOpen(false);
                      pendingPinCbRef.current?.();
                      pendingPinCbRef.current = null;
                    } else {
                      setPinError('Wrong PIN');
                    }
                  }
                }}
                className="px-4 py-2 rounded-xl bg-[#147D83] text-white text-xs font-bold cursor-pointer"
              >
                {hasWebVaultPin() ? 'Unlock' : 'Save PIN'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Delete Note Confirmation */}
      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title={strings.noteDeleteTitle}
        body={strings.noteDeleteBody}
        confirmLabel={strings.confirmDelete}
        cancelLabel={strings.cancel}
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) {
            onDeleteNote(deleteTarget.id);
            if (editingNote?.id === deleteTarget.id) {
              setEditingNote(null);
            }
            setDeleteTarget(null);
          }
        }}
      />
    </div>
  );
};
