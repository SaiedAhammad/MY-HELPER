import { DownloadQuality, LanguageCode } from '../types/app';

export interface StringResources {
  appName: string;
  splashSubtitle: string;
  navHome: string;
  navDownloads: string;
  navAiHub: string;
  navNotebook: string;
  navNotebookShort: string;
  navMyApps: string;
  navVpn: string;
  navSettings: string;
  menuTitle: string;
  menuTools: string;
  menuOpenSettings: string;
  menuAccount: string;
  menuCloudSynced: string;
  menuSwitchAccount: string;
  menuSignOut: string;
  menuAndroidZip: string;

  // Auth Gate
  authTitle: string;
  authSubtitle: string;
  authSignInGoogle: string;
  authSigningIn: string;
  authError: string;
  authKeepNote: string;
  signedInAs: string;

  // Home
  homeLinkPlaceholder: string;
  homeLinkLabel: string;
  paste: string;
  clear: string;
  downloadBtn: string;
  downloadingBtn: string;
  pausedBtn: string;
  readyStatus: string;
  liveSpeed: string;
  queuedCount: string;
  invalidUrlError: string;
  unsupportedSocialLinkError: string;
  htmlWebpageError: string;
  clipboardError: string;
  wifiOnlyBlocked: string;
  sharedLinkReceived: string;
  noActiveSpeed: string;
  qualityLabel: string;
  qualityBest: string;
  quality8k: string;
  quality4k: string;
  quality1080p: string;
  quality720p: string;
  quality480p: string;
  qualityAudio: string;
  qualityThumbnail: string;
  vpnTitle: string;
  vpnSubtitle: string;
  vpnWebHint: string;
  vpnMoreTools: string;
  videoEngineNote: string;
  imageResizeNote: string;

  // Downloads
  downloadsTitle: string;
  searchPlaceholder: string;
  filterAll: string;
  filterImage: string;
  filterMedia: string;
  filterDocument: string;
  filterOther: string;
  activeSection: string;
  finishedSection: string;
  noActiveDownloads: string;
  noFinishedDownloads: string;
  noSearchResults: string;
  statusQueued: string;
  statusDownloading: string;
  statusPaused: string;
  statusCompleted: string;
  statusFailed: string;
  statusCancelled: string;
  actionPause: string;
  actionResume: string;
  actionRetry: string;
  actionRedownload: string;
  actionCancel: string;
  actionOpen: string;
  actionSaveDevice: string;
  actionShare: string;
  actionDelete: string;
  cloudRecordOnlyNote: string;
  rangeNotSupportedNote: string;
  deleteDownloadTitle: string;
  deleteDownloadBody: string;
  confirmDelete: string;
  cancel: string;
  close: string;
  previewUnavailable: string;
  shareSuccess: string;
  shareLinkCopied: string;
  downloadCompleteTitle: string;
  downloadCompleteBody: string;
  storageSavedNote: string;

  // AI Hub
  aiHubTitle: string;
  aiHubSubtitle: string;
  aiAddBtn: string;
  aiAddModalTitle: string;
  aiNameLabel: string;
  aiNamePlaceholder: string;
  aiUrlLabel: string;
  aiUrlPlaceholder: string;
  aiRemoveTitle: string;
  aiRemoveBody: string;
  aiOpen: string;
  aiLogout: string;
  aiMarkSignedIn: string;
  aiStatusSignedIn: string;
  aiStatusReady: string;
  aiSessionNote: string;
  aiOpenedNotice: string;
  aiLogoutNotice: string;
  aiInAppBlockedNote: string;
  aiShortcutsTab: string;
  aiBuiltInToolsHeading: string;
  aiLiveTranslateTitle: string;
  aiLiveTranslateDesc: string;
  aiVoiceStudioTitle: string;
  aiVoiceStudioDesc: string;
  aiAnalyzeDocsTitle: string;
  aiAnalyzeDocsDesc: string;
  aiTranscribeTitle: string;
  aiTranscribeDesc: string;
  aiLiveStatusActive: string;
  aiLiveStatusConnecting: string;
  aiLiveStatusReady: string;
  aiTargetLanguageLabel: string;
  aiVoiceLabel: string;
  aiVoiceMirrorDefault: string;
  aiStartTranslateBtn: string;
  aiStopLiveBtn: string;
  aiSpokenInputLabel: string;
  aiTranslatedOutputLabel: string;
  aiLivePlaceholderInput: string;
  aiLivePlaceholderOutput: string;
  aiCopiedNotice: string;
  aiCopyBtn: string;
  aiToolConnectionError: string;
  aiMicPermissionError: string;
  aiDocDropPrompt: string;
  aiDocClickReplace: string;
  aiDocFormatsHint: string;
  aiDocUnsupportedFile: string;
  aiDocSelectFirst: string;
  aiDocSummarizeBtn: string;
  aiDocExtractBtn: string;
  aiDocQaBtn: string;
  aiDocAnalyzing: string;
  aiDocSummaryTitle: string;
  aiDocKeyMetrics: string;
  aiDocExtractedRecords: string;
  aiDocActionItems: string;
  aiDocEntities: string;
  aiDocSampleQ1: string;
  aiDocSampleQ2: string;
  aiDocSampleQ3: string;
  aiDocAskPlaceholder: string;
  aiAskBtn: string;
  aiTranscribeLiveTab: string;
  aiTranscribeFileTab: string;
  aiSpokenLanguageLabel: string;
  aiStartTranscribeBtn: string;
  aiUploadAudioBtn: string;
  aiRecordClipBtn: string;
  aiStopRecordBtn: string;
  aiTranscribeBtn: string;
  aiTranscribing: string;
  aiLanguageHintPlaceholder: string;
  aiTimestampsOption: string;
  aiTranscriptOutputLabel: string;
  aiTranscriptLivePlaceholder: string;
  aiTranscriptFilePlaceholder: string;

  // Notebook (Google Keep style)
  notebookTitle: string;
  notebookSubtitle: string;
  noteTakePlaceholder: string;
  noteTitlePlaceholder: string;
  noteBodyPlaceholder: string;
  noteNewChecklist: string;
  noteAddListItem: string;
  noteChecklistToggle: string;
  noteTextModeToggle: string;
  notePin: string;
  noteUnpin: string;
  noteArchive: string;
  noteUnarchive: string;
  noteCopy: string;
  noteCopied: string;
  noteColorLabel: string;
  noteLabelsPlaceholder: string;
  noteAddLabel: string;
  noteTabNotes: string;
  noteTabPinned: string;
  noteTabChecklists: string;
  noteTabArchive: string;
  noteSearchPlaceholder: string;
  notePinnedHeading: string;
  noteOthersHeading: string;
  noteGridView: string;
  noteListView: string;
  noteEmptyTitle: string;
  noteEmptyBody: string;
  noteArchiveEmptyTitle: string;
  noteArchiveEmptyBody: string;
  noteDeleteTitle: string;
  noteDeleteBody: string;
  noteEditedAt: string;
  noteCloseAndSave: string;
  noteCompletedCount: string;
  noteAllLabels: string;

  // My Apps
  myAppsTitle: string;
  addAppBtn: string;
  emptyMyAppsTitle: string;
  emptyMyAppsBody: string;
  appNameLabel: string;
  appNamePlaceholder: string;
  appUrlLabel: string;
  appUrlPlaceholder: string;
  appColorLabel: string;
  fetchingLogo: string;
  saveApp: string;
  editAppTitle: string;
  addAppModalTitle: string;
  editAction: string;
  deleteAction: string;
  addToHomeScreen: string;
  deleteAppTitle: string;
  deleteAppBody: string;
  homeScreenInstructionsTitle: string;
  homeScreenInstructionsBody: string;
  openInBrowserTab: string;
  webViewBlockedNote: string;
  webViewExit: string;
  webViewReload: string;
  webViewMenuHint: string;

  // Settings
  settingsTitle: string;
  sectionGeneral: string;
  languageLabel: string;
  languageEnglish: string;
  languageBengali: string;
  themeLabel: string;
  themeSystem: string;
  themeLight: string;
  themeDark: string;
  defaultQualityLabel: string;
  defaultQualityHint: string;
  sectionDownloads: string;
  downloadFolderLabel: string;
  downloadFolderBrowserNote: string;
  wifiOnlyLabel: string;
  wifiOnlyHint: string;
  wifiOnlyUnavailableNote: string;
  simultaneousLabel: string;
  simultaneousHint: string;
  notificationsLabel: string;
  notificationsHint: string;
  notificationsBlockedNote: string;
  sectionData: string;
  clearWebDataLabel: string;
  clearWebDataHint: string;
  clearWebDataConfirmTitle: string;
  clearWebDataConfirmBody: string;
  clearWebDataAction: string;
  dataClearedNotice: string;
  sectionAbout: string;
  versionLabel: string;
  versionValue: string;
  phaseLabel: string;
  phaseValue: string;
  localOnlyNote: string;
  androidSourceTitle: string;
  androidSourceHint: string;
  downloadAndroidZip: string;
  androidZipPreparing: string;
  androidZipError: string;
  folderDialogTitle: string;
  folderInputLabel: string;
  folderSaveBtn: string;
  githubUpdatesTitle: string;
  githubUpdatesHint: string;
  githubRepoLabel: string;
  githubRepoPlaceholder: string;
  githubSaveRepo: string;
  githubCheckUpdate: string;
  githubChecking: string;
  githubDownloadApk: string;
  githubUpToDate: string;
  githubUpdateFound: string;
  githubInvalidRepo: string;
  githubCheckFailed: string;
  githubNoReleaseYet: string;
  allToolsHeading: string;
  toolMyAppsDesc: string;
  toolLiveTranslatorDesc: string;
  toolDownloadsDesc: string;
  toolAiHubDesc: string;
  toolNotesDesc: string;
  toolVpnDesc: string;
  toolCheckUpdates: string;
  toolCheckUpdatesDesc: string;
  toolSettingsDesc: string;
  updateDialogTitle: string;
  updateLater: string;
  updateReleaseNotes: string;
  updateNoNotes: string;
}

export function getQualityLabel(strings: StringResources, q: DownloadQuality): string {
  switch (q) {
    case '8k': return strings.quality8k;
    case '4k': return strings.quality4k;
    case '1080p': return strings.quality1080p;
    case '720p': return strings.quality720p;
    case '480p': return strings.quality480p;
    case 'audio': return strings.qualityAudio;
    case 'thumbnail': return strings.qualityThumbnail;
    default: return strings.qualityBest;
  }
}

export const STRINGS: Record<LanguageCode, StringResources> = {
  en: {
    appName: 'My Helper',
    splashSubtitle: 'Downloads, AI Hub & Web Apps',
    navHome: 'Home',
    navDownloads: 'Downloads',
    navAiHub: 'AI Hub',
    navNotebook: 'Notebook',
    navNotebookShort: 'Notes',
    navMyApps: 'My Apps',
    navVpn: 'VPN',
    navSettings: 'Settings',
    menuTitle: 'Menu',
    menuTools: 'Settings',
    menuOpenSettings: 'Settings',
    menuAccount: 'Google Account',
    menuCloudSynced: 'Synced to cloud',
    menuSwitchAccount: 'Switch account',
    menuSignOut: 'Sign out',
    menuAndroidZip: 'Android Source (.zip)',

    authTitle: 'Welcome to My Helper',
    authSubtitle: 'Sign in with Google to protect and sync your apps, AI shortcuts, settings, and download history.',
    authSignInGoogle: 'Continue with Google',
    authSigningIn: 'Signing in...',
    authError: 'Sign-in could not be completed. Please try again.',
    authKeepNote: 'Even if you delete the app from your phone, your saved records remain safely in your Google-backed cloud.',
    signedInAs: 'Signed in as',

    homeLinkPlaceholder: 'Paste a direct file, image, or media link...',
    homeLinkLabel: 'Download link',
    paste: 'Paste',
    clear: 'Clear',
    downloadBtn: 'Download',
    downloadingBtn: 'Pause',
    pausedBtn: 'Resume',
    readyStatus: 'Ready to download',
    liveSpeed: 'Speed',
    queuedCount: 'in queue',
    invalidUrlError: 'Please enter a valid http:// or https:// link.',
    unsupportedSocialLinkError: 'YouTube, Facebook, Instagram, and TikTok downloading runs inside the Android APK using the built-in yt-dlp + ffmpeg engine. In this web preview, use direct file/image links (.mp4, .jpg, .pdf, .zip).',
    htmlWebpageError: 'This link returned a webpage (HTML), not a direct file or video download.',
    clipboardError: 'Clipboard access was blocked. Paste the link manually.',
    wifiOnlyBlocked: 'Wi-Fi only is enabled. Connect to Wi-Fi or turn it off in Settings.',
    sharedLinkReceived: 'Link loaded from share.',
    noActiveSpeed: '0 B/s',
    qualityLabel: 'Quality',
    qualityBest: 'Original',
    quality8k: '8K',
    quality4k: '4K',
    quality1080p: '1080p',
    quality720p: '720p',
    quality480p: '480p',
    qualityAudio: 'Audio',
    qualityThumbnail: 'Thumbnail',
    vpnTitle: 'VPN',
    vpnSubtitle: '20+ live free public servers (.ovpn)',
    vpnWebHint: 'Download any .ovpn profile here, or connect directly inside the Android APK.',
    vpnMoreTools: 'More VPN Tools',
    videoEngineNote: 'Selected quality is saved. Streaming sites (like YouTube) need native yt-dlp inside the Android app.',
    imageResizeNote: 'Images automatically scale down to your chosen resolution when smaller than the original.',

    downloadsTitle: 'Downloads',
    searchPlaceholder: 'Search by file name or link',
    filterAll: 'All',
    filterImage: 'Images',
    filterMedia: 'Media',
    filterDocument: 'Docs',
    filterOther: 'Other',
    activeSection: 'Active',
    finishedSection: 'Finished',
    noActiveDownloads: 'No active downloads right now.',
    noFinishedDownloads: 'Finished downloads will appear here.',
    noSearchResults: 'No files match your search or filter.',
    statusQueued: 'Queued',
    statusDownloading: 'Downloading',
    statusPaused: 'Paused',
    statusCompleted: 'Completed',
    statusFailed: 'Failed',
    statusCancelled: 'Cancelled',
    actionPause: 'Pause',
    actionResume: 'Resume',
    actionRetry: 'Retry',
    actionRedownload: 'Download again',
    actionCancel: 'Cancel',
    actionOpen: 'Open',
    actionSaveDevice: 'Save',
    actionShare: 'Share',
    actionDelete: 'Delete',
    cloudRecordOnlyNote: 'Saved in cloud history. Tap Download again to fetch a fresh copy on this device.',
    rangeNotSupportedNote: 'This server does not support resume; restarting from start.',
    deleteDownloadTitle: 'Delete download?',
    deleteDownloadBody: 'This removes the record from your cloud history and device storage.',
    confirmDelete: 'Delete',
    cancel: 'Cancel',
    close: 'Close',
    previewUnavailable: 'Inline preview is not available for this file type. Save it to open on your device.',
    shareSuccess: 'File shared.',
    shareLinkCopied: 'Link copied to clipboard.',
    downloadCompleteTitle: 'Download complete',
    downloadCompleteBody: 'Saved to',
    storageSavedNote: 'Download records stay synced in your Google account even after reinstalling.',

    aiHubTitle: 'AI Hub',
    aiHubSubtitle: 'One-click AI access inside My Helper. Add more AIs with +, keep logins saved, and log out anytime.',
    aiAddBtn: 'Add AI',
    aiAddModalTitle: 'Add AI tool',
    aiNameLabel: 'AI name',
    aiNamePlaceholder: 'Example: DeepSeek, Grok, Copilot',
    aiUrlLabel: 'Website link',
    aiUrlPlaceholder: 'https://chat.deepseek.com',
    aiRemoveTitle: 'Remove AI?',
    aiRemoveBody: 'This removes the custom AI shortcut from your AI Hub.',
    aiOpen: 'Open',
    aiLogout: 'Log out',
    aiMarkSignedIn: 'Keep signed in',
    aiStatusSignedIn: 'Active',
    aiStatusReady: 'Tap to open',
    aiSessionNote: 'AI tools open inside the app frame here. If a provider blocks web frames, tap the top-right menu inside the view to open it directly. On Android WebView, logins persist seamlessly inside the app.',
    aiOpenedNotice: 'opened inside My Helper.',
    aiLogoutNotice: 'Sign-out page opened for',
    aiInAppBlockedNote: 'If this AI blocks web frames, use the corner menu → Open in new tab. In the native Android app, it opens directly inside WebView.',
    aiShortcutsTab: 'AI Shortcuts',
    aiBuiltInToolsHeading: 'Built-in AI Studio',
    aiLiveTranslateTitle: 'Live Translator',
    aiLiveTranslateDesc: 'Real-time voice-to-voice translation across 70+ languages.',
    aiVoiceStudioTitle: 'Live Translator',
    aiVoiceStudioDesc: 'Real-time voice translation on top with audio transcription right below.',
    aiAnalyzeDocsTitle: 'Analyze Docs',
    aiAnalyzeDocsDesc: 'Upload PDF, Word, Excel, or PowerPoint to summarize, extract data, and ask questions.',
    aiTranscribeTitle: 'Transcribe audio',
    aiTranscribeDesc: 'Live microphone speech-to-text or upload/record audio files.',
    aiLiveStatusActive: 'Live',
    aiLiveStatusConnecting: 'Connecting...',
    aiLiveStatusReady: 'Ready',
    aiTargetLanguageLabel: 'Translate into',
    aiVoiceLabel: 'Output voice',
    aiVoiceMirrorDefault: 'Mirror speaker voice (default)',
    aiStartTranslateBtn: 'Start live translation',
    aiStopLiveBtn: 'Stop',
    aiSpokenInputLabel: 'Spoken audio',
    aiTranslatedOutputLabel: 'Translated speech',
    aiLivePlaceholderInput: 'Tap "Start live translation" and speak into your microphone...',
    aiLivePlaceholderOutput: 'Translated text and 24kHz audio output will stream here in real time.',
    aiCopiedNotice: 'Copied to clipboard.',
    aiCopyBtn: 'Copy',
    aiToolConnectionError: 'Connection to the live Gemini session was interrupted.',
    aiMicPermissionError: 'Microphone access is required for live audio.',
    aiDocDropPrompt: 'Drop a file here or tap to browse',
    aiDocClickReplace: 'Tap to choose a different file',
    aiDocFormatsHint: 'Supports PDF (.pdf), Word (.docx), Excel (.xlsx), and PowerPoint (.pptx)',
    aiDocUnsupportedFile: 'Unsupported file type. Please choose a .pdf, .docx, .xlsx, or .pptx file.',
    aiDocSelectFirst: 'Please upload a PDF, Word, Excel, or PowerPoint file first.',
    aiDocSummarizeBtn: 'Summarize key points',
    aiDocExtractBtn: 'Extract structured data',
    aiDocQaBtn: 'Ask questions',
    aiDocAnalyzing: 'Analyzing document with Gemini...',
    aiDocSummaryTitle: 'Key Summary',
    aiDocKeyMetrics: 'Key Metrics',
    aiDocExtractedRecords: 'Extracted Details',
    aiDocActionItems: 'Action Items',
    aiDocEntities: 'Mentioned Entities & Dates',
    aiDocSampleQ1: 'What are the main takeaways?',
    aiDocSampleQ2: 'List all key numbers, dates, and amounts.',
    aiDocSampleQ3: 'What risks or next steps are noted?',
    aiDocAskPlaceholder: 'Ask any question grounded in this file...',
    aiAskBtn: 'Ask',
    aiTranscribeLiveTab: 'Live Mic',
    aiTranscribeFileTab: 'Upload / Record',
    aiSpokenLanguageLabel: 'Spoken language',
    aiStartTranscribeBtn: 'Start live transcription',
    aiUploadAudioBtn: 'Upload audio file',
    aiRecordClipBtn: 'Record clip',
    aiStopRecordBtn: 'Stop recording',
    aiTranscribeBtn: 'Transcribe',
    aiTranscribing: 'Transcribing audio...',
    aiLanguageHintPlaceholder: 'Optional language hint (e.g. Bengali, English)',
    aiTimestampsOption: 'Include speaker labels & timestamps',
    aiTranscriptOutputLabel: 'Transcript',
    aiTranscriptLivePlaceholder: 'Tap "Start live transcription" and speak to stream live text...',
    aiTranscriptFilePlaceholder: 'Upload an audio file (.mp3, .wav, .m4a, .webm) or record a clip to transcribe.',

    myAppsTitle: 'My Apps',
    addAppBtn: 'Add app',
    emptyMyAppsTitle: 'No web apps yet',
    emptyMyAppsBody: 'Enter any website link and name to pull its real logo and open it full screen.',
    appNameLabel: 'App name',
    appNamePlaceholder: 'Example: News, Notes, Drive',
    appUrlLabel: 'Website link',
    appUrlPlaceholder: 'https://example.com',
    appColorLabel: 'Fallback color',
    fetchingLogo: 'Fetching main logo...',
    saveApp: 'Save',
    editAppTitle: 'Edit web app',
    addAppModalTitle: 'Add web app',
    editAction: 'Edit',
    deleteAction: 'Delete',
    addToHomeScreen: 'Add to home screen',
    deleteAppTitle: 'Remove web app?',
    deleteAppBody: 'This shortcut icon will be removed from My Apps.',
    homeScreenInstructionsTitle: 'Add to home screen',
    homeScreenInstructionsBody: 'In Chrome on Android, open the browser menu (three dots) and tap "Add to Home screen". On iPhone Safari, tap Share then "Add to Home Screen".',
    openInBrowserTab: 'Open in new tab',
    webViewBlockedNote: 'This site blocks embedded full-screen frames. In the native Android app, it opens directly inside WebView.',
    webViewExit: 'Exit',
    webViewReload: 'Reload',
    webViewMenuHint: 'Long-press or tap menu on any icon to edit, pin, or delete.',

    notebookTitle: 'Notebook',
    notebookSubtitle: 'Quick notes, checklists, pins & colors synced to your Google cloud.',
    noteTakePlaceholder: 'Take a note...',
    noteTitlePlaceholder: 'Title',
    noteBodyPlaceholder: 'Take a note...',
    noteNewChecklist: 'New list',
    noteAddListItem: 'List item',
    noteChecklistToggle: 'Show checkboxes',
    noteTextModeToggle: 'Hide checkboxes',
    notePin: 'Pin note',
    noteUnpin: 'Unpin note',
    noteArchive: 'Archive',
    noteUnarchive: 'Unarchive',
    noteCopy: 'Copy',
    noteCopied: 'Note copied',
    noteColorLabel: 'Color',
    noteLabelsPlaceholder: 'Add label...',
    noteAddLabel: 'Add',
    noteTabNotes: 'Notes',
    noteTabPinned: 'Pinned',
    noteTabChecklists: 'Checklists',
    noteTabArchive: 'Archive',
    noteSearchPlaceholder: 'Search your notes',
    notePinnedHeading: 'Pinned',
    noteOthersHeading: 'Others',
    noteGridView: 'Grid view',
    noteListView: 'List view',
    noteEmptyTitle: 'Notes you add appear here',
    noteEmptyBody: 'Tap "Take a note..." above to jot down an idea, checklist, or quick reminder.',
    noteArchiveEmptyTitle: 'Your archived notes appear here',
    noteArchiveEmptyBody: 'Archive notes to keep your notebook tidy without deleting them.',
    noteDeleteTitle: 'Delete note?',
    noteDeleteBody: 'This note will be permanently deleted from this device and your cloud account.',
    noteEditedAt: 'Edited',
    noteCloseAndSave: 'Save & Close',
    noteCompletedCount: 'completed',
    noteAllLabels: 'All labels',

    settingsTitle: 'Settings',
    sectionGeneral: 'General',
    languageLabel: 'Language',
    languageEnglish: 'English',
    languageBengali: 'বাংলা',
    themeLabel: 'Theme',
    themeSystem: 'System',
    themeLight: 'Light',
    themeDark: 'Dark',
    defaultQualityLabel: 'Default quality',
    defaultQualityHint: 'Pre-selected quality for downloads.',
    sectionDownloads: 'Downloads',
    downloadFolderLabel: 'Download folder',
    downloadFolderBrowserNote: 'Used by the Android app; browsers save to your default Downloads folder.',
    wifiOnlyLabel: 'Wi-Fi only',
    wifiOnlyHint: 'Pause new downloads on mobile data.',
    wifiOnlyUnavailableNote: 'Browser does not expose network type on this device.',
    simultaneousLabel: 'Simultaneous downloads',
    simultaneousHint: 'Maximum parallel active downloads (1–3).',
    notificationsLabel: 'Notifications',
    notificationsHint: 'Notify when a download completes.',
    notificationsBlockedNote: 'Notification permission is blocked in your browser settings.',
    sectionData: 'Storage & Privacy',
    clearWebDataLabel: 'Clear local web cache',
    clearWebDataHint: 'Removes cached blobs on this device. Cloud history stays safe.',
    clearWebDataConfirmTitle: 'Clear local cache?',
    clearWebDataConfirmBody: 'Cached files on this device will be cleared, while your Google-synced download history and apps stay safe.',
    clearWebDataAction: 'Clear cache',
    dataClearedNotice: 'Local cache cleared. Cloud records kept safe.',
    sectionAbout: 'About',
    versionLabel: 'Version',
    versionValue: '1.0.0',
    phaseLabel: 'Release',
    phaseValue: 'Final',
    localOnlyNote: 'Personal helper app. No ads, no tracking.',
    androidSourceTitle: 'Native Android project (Kotlin + Compose)',
    androidSourceHint: 'Download the GitHub-ready Android Studio source code with AI Hub, true black Dark mode, transparent bottom bar, Room, OkHttp, WebView, and your edited robot icon.',
    downloadAndroidZip: 'Download Android Source (.zip)',
    androidZipPreparing: 'Preparing zip...',
    androidZipError: 'Could not generate the zip right now.',
    folderDialogTitle: 'Download folder path',
    folderInputLabel: 'Folder name',
    folderSaveBtn: 'Save',
    githubUpdatesTitle: 'GitHub APK Download & Updates',
    githubUpdatesHint: 'Push this project to GitHub once—GitHub Actions automatically builds the installable APK with no Android Studio needed. Enter your repo below to download or check updates anytime.',
    githubRepoLabel: 'GitHub repo (owner/repo or URL)',
    githubRepoPlaceholder: 'username/my-helper',
    githubSaveRepo: 'Save repo',
    githubCheckUpdate: 'Check updates',
    githubChecking: 'Checking...',
    githubDownloadApk: 'Download latest APK',
    githubUpToDate: 'Latest release ready',
    githubUpdateFound: 'Update available',
    githubInvalidRepo: 'Enter a valid GitHub repo like username/my-helper.',
    githubCheckFailed: 'Could not reach GitHub releases right now.',
    githubNoReleaseYet: 'No APK release published yet. Run Actions → Build & Release Android APK on GitHub first.',
    allToolsHeading: 'Tools',
    toolMyAppsDesc: 'Open, add & pin your web apps',
    toolLiveTranslatorDesc: 'Live translation & audio transcribe',
    toolDownloadsDesc: 'Paste links, preview & download',
    toolAiHubDesc: 'AI shortcuts & voice/doc tools',
    toolNotesDesc: 'Quick Keep-style notes & lists',
    toolVpnDesc: 'Protected tunnel & servers',
    toolCheckUpdates: 'Check Updates',
    toolCheckUpdatesDesc: 'Version & release notes',
    toolSettingsDesc: 'Language, Light/Dark & repo',
    updateDialogTitle: 'Update Available',
    updateLater: 'Later',
    updateReleaseNotes: 'Release Notes',
    updateNoNotes: 'Includes performance improvements and bug fixes.',
  },
  bn: {
    appName: 'মাই হেলপার',
    splashSubtitle: 'ডাউনলোড, AI Hub ও ওয়েব অ্যাপ',
    navHome: 'হোম',
    navDownloads: 'ডাউনলোড',
    navAiHub: 'AI Hub',
    navNotebook: 'নোটবুক',
    navNotebookShort: 'নোট',
    navMyApps: 'আমার অ্যাপ',
    navVpn: 'VPN',
    navSettings: 'সেটিংস',
    menuTitle: 'মেনু',
    menuTools: 'সেটিংস',
    menuOpenSettings: 'সেটিংস',
    menuAccount: 'Google অ্যাকাউন্ট',
    menuCloudSynced: 'ক্লাউডে সংরক্ষিত',
    menuSwitchAccount: 'অ্যাকাউন্ট পরিবর্তন',
    menuSignOut: 'লগ আউট',
    menuAndroidZip: 'অ্যান্ড্রয়েড সোর্স (.zip)',

    authTitle: 'মাই হেলপারে স্বাগতম',
    authSubtitle: 'Google দিয়ে লগইন করুন যাতে আপনার অ্যাপ, AI Hub, সেটিংস ও ডাউনলোডের রেকর্ড নিরাপদে সেভ থাকে।',
    authSignInGoogle: 'Google দিয়ে লগইন করুন',
    authSigningIn: 'লগইন হচ্ছে...',
    authError: 'লগইন করা যায়নি। আবার চেষ্টা করুন।',
    authKeepNote: 'মোবাইল থেকে অ্যাপ মুছে ফেললেও আপনার সব রেকর্ড Google অ্যাকাউন্টের সাথে ক্লাউডে নিরাপদ থাকবে।',
    signedInAs: 'লগইন করা আছে:',

    homeLinkPlaceholder: 'সরাসরি ফাইল, ছবি বা মিডিয়ার লিংক পেস্ট করুন...',
    homeLinkLabel: 'ডাউনলোড লিংক',
    paste: 'পেস্ট',
    clear: 'মুছুন',
    downloadBtn: 'ডাউনলোড',
    downloadingBtn: 'থামান',
    pausedBtn: 'চালান',
    readyStatus: 'ডাউনলোডের জন্য প্রস্তুত',
    liveSpeed: 'গতি',
    queuedCount: 'অপেক্ষমাণ',
    invalidUrlError: 'দয়া করে সঠিক http:// বা https:// লিংক দিন।',
    unsupportedSocialLinkError: 'YouTube, Facebook, Instagram ও TikTok ভিডিও ডাউনলোড এখন অ্যান্ড্রয়েড APK-র ভেতরে বিল্ট-ইন yt-dlp + ffmpeg ইঞ্জিন দিয়ে সরাসরি চলে। এই ওয়েব প্রিভিউতে শুধু সরাসরি ফাইল/ছবির লিংক (.mp4, .jpg, .pdf, .zip) কাজ করে।',
    htmlWebpageError: 'এই লিংক থেকে কোনো ভিডিও বা ফাইল পাওয়া যায়নি, শুধু ওয়েবপেজ (HTML) এসেছে। তাই এটি সেভ করা হয়নি।',
    clipboardError: 'ক্লিপবোর্ড পড়া যায়নি। লিংকটি হাতে পেস্ট করুন।',
    wifiOnlyBlocked: 'শুধু ওয়াই-ফাই চালু আছে। ওয়াই-ফাই দিন অথবা সেটিংস থেকে বন্ধ করুন।',
    sharedLinkReceived: 'শেয়ার থেকে লিংক পাওয়া গেছে।',
    noActiveSpeed: '০ B/s',
    qualityLabel: 'কোয়ালিটি',
    qualityBest: 'অরিজিনাল',
    quality8k: '8K',
    quality4k: '4K',
    quality1080p: '1080p',
    quality720p: '720p',
    quality480p: '480p',
    qualityAudio: 'অডিও',
    qualityThumbnail: 'থাম্বনেইল',
    vpnTitle: 'VPN',
    vpnSubtitle: '২০+ ফ্রি পাবলিক সার্ভার (.ovpn)',
    vpnWebHint: 'এখান থেকে যেকোনো .ovpn ফাইল নামান, অথবা Android APK-এর ভেতরে সরাসরি কানেক্ট করুন।',
    vpnMoreTools: 'আরও VPN ফিচার',
    videoEngineNote: 'নির্বাচিত কোয়ালিটি সেভ থাকে। YouTube-এর মতো স্ট্রিমিং সাইটের জন্য নেটিভ অ্যান্ড্রয়েড অ্যাপে yt-dlp দরকার।',
    imageResizeNote: 'বড় ছবির ক্ষেত্রে পছন্দের সাইজে (4K/1080p/720p/480p) রিসাইজ হয়ে ডাউনলোড হয়।',

    downloadsTitle: 'ডাউনলোড',
    searchPlaceholder: 'ফাইলের নাম বা লিংক খুঁজুন',
    filterAll: 'সব',
    filterImage: 'ছবি',
    filterMedia: 'মিডিয়া',
    filterDocument: 'ডকুমেন্ট',
    filterOther: 'অন্যান্য',
    activeSection: 'চলমান',
    finishedSection: 'সম্পন্ন',
    noActiveDownloads: 'এখন কোনো ডাউনলোড চলছে না।',
    noFinishedDownloads: 'সম্পন্ন ডাউনলোডগুলো এখানে দেখাবে।',
    noSearchResults: 'এই খোঁজ বা ফিল্টারে কোনো ফাইল পাওয়া যায়নি।',
    statusQueued: 'অপেক্ষমাণ',
    statusDownloading: 'ডাউনলোড হচ্ছে',
    statusPaused: 'বিরতিতে',
    statusCompleted: 'সম্পন্ন',
    statusFailed: 'ব্যর্থ',
    statusCancelled: 'বাতিল',
    actionPause: 'বিরতি',
    actionResume: 'চালান',
    actionRetry: 'আবার চেষ্টা',
    actionRedownload: 'আবার নামান',
    actionCancel: 'বাতিল',
    actionOpen: 'খুলুন',
    actionSaveDevice: 'সেভ',
    actionShare: 'শেয়ার',
    actionDelete: 'মুছুন',
    cloudRecordOnlyNote: 'ক্লাউডে রেকর্ড আছে। এই ডিভাইসে নতুন করে নিতে "আবার নামান" চাপুন।',
    rangeNotSupportedNote: 'এই সার্ভার বিরতি থেকে চালানো সমর্থন করে না; শুরু থেকে হচ্ছে।',
    deleteDownloadTitle: 'ডাউনলোড মুছবেন?',
    deleteDownloadBody: 'এটি ক্লাউড রেকর্ড ও এই ডিভাইস থেকে ফাইলটি সরিয়ে ফেলবে।',
    confirmDelete: 'মুছুন',
    cancel: 'বাতিল',
    close: 'বন্ধ করুন',
    previewUnavailable: 'এই ফাইলের ধরন এখানে প্রিভিউ করা যায় না। ডিভাইসে খোলার জন্য সেভ করুন।',
    shareSuccess: 'ফাইল শেয়ার হয়েছে।',
    shareLinkCopied: 'লিংক কপি করা হয়েছে।',
    downloadCompleteTitle: 'ডাউনলোড সম্পন্ন',
    downloadCompleteBody: 'সংরক্ষিত হয়েছে:',
    storageSavedNote: 'অ্যাপ মুছে ফেললেও ডাউনলোডের রেকর্ড Google অ্যাকাউন্টে নিরাপদ থাকে।',

    aiHubTitle: 'AI Hub',
    aiHubSubtitle: 'এক ক্লিকে অ্যাপের ভেতরেই AI ব্যবহার করুন। + দিয়ে আরও AI যোগ করুন, লগইন সেভ রাখুন ও চাইলে লগ আউট করুন।',
    aiAddBtn: 'AI যোগ করুন',
    aiAddModalTitle: 'নতুন AI যোগ করুন',
    aiNameLabel: 'AI-এর নাম',
    aiNamePlaceholder: 'যেমন: DeepSeek, Grok, Copilot',
    aiUrlLabel: 'ওয়েবসাইট লিংক',
    aiUrlPlaceholder: 'https://chat.deepseek.com',
    aiRemoveTitle: 'AI মুছবেন?',
    aiRemoveBody: 'এই কাস্টম AI শর্টকাটটি AI Hub থেকে মুছে যাবে।',
    aiOpen: 'খুলুন',
    aiLogout: 'লগ আউট',
    aiMarkSignedIn: 'লগইন চালু রাখুন',
    aiStatusSignedIn: 'সক্রিয়',
    aiStatusReady: 'খুলতে চাপুন',
    aiSessionNote: 'AI সাইটগুলো এখানে অ্যাপের ভেতরেই খোলে। কোনো সাইট ওয়েব ফ্রেম আটকে রাখলে উপরের কোণার মেনু থেকে খুলতে পারবেন। নেটিভ অ্যান্ড্রয়েড অ্যাপের WebView-তে সব লগইন স্থায়ীভাবে সেভ থাকে।',
    aiOpenedNotice: 'অ্যাপের ভেতরে খোলা হয়েছে।',
    aiLogoutNotice: 'লগ আউট পেজ খোলা হয়েছে:',
    aiInAppBlockedNote: 'এই সাইটটি ওয়েব ফ্রেম আটকে রাখলে উপরের কোণার মেনু থেকে নতুন ট্যাবে খুলুন। নেটিভ অ্যান্ড্রয়েড অ্যাপে এটি সরাসরি WebView-তে খুলবে।',
    aiShortcutsTab: 'AI শর্টকাট',
    aiBuiltInToolsHeading: 'বিল্ট-ইন AI স্টুডিও',
    aiLiveTranslateTitle: 'লাইভ ট্রান্সলেটর',
    aiLiveTranslateDesc: 'রিয়েল-টাইমে ৭০+ ভাষায় সরাসরি কথা বলে অনুবাদ শুনুন।',
    aiVoiceStudioTitle: 'লাইভ ট্রান্সলেটর',
    aiVoiceStudioDesc: 'উপরে লাইভ ভয়েস অনুবাদ এবং নিচে অডিও ট্রান্সক্রিপ্ট একসাথে।',
    aiAnalyzeDocsTitle: 'এনালাইজ ডক্স',
    aiAnalyzeDocsDesc: 'PDF, Word, Excel বা PowerPoint থেকে সারসংক্ষেপ, ডেটা ও প্রশ্নোত্তর পান।',
    aiTranscribeTitle: 'অডিও ট্রান্সক্রিপ্ট',
    aiTranscribeDesc: 'লাইভ মাইক্রোফোন বা রেকর্ড/আপলোড করা অডিও থেকে টেক্সট তৈরি করুন।',
    aiLiveStatusActive: 'লাইভ',
    aiLiveStatusConnecting: 'সংযুক্ত হচ্ছে...',
    aiLiveStatusReady: 'প্রস্তুত',
    aiTargetLanguageLabel: 'অনুবাদের ভাষা',
    aiVoiceLabel: 'কণ্ঠস্বর',
    aiVoiceMirrorDefault: 'বক্তার কণ্ঠের মতো (ডিফল্ট)',
    aiStartTranslateBtn: 'লাইভ অনুবাদ শুরু করুন',
    aiStopLiveBtn: 'থামান',
    aiSpokenInputLabel: 'বলা কথা',
    aiTranslatedOutputLabel: 'অনূদিত কথা',
    aiLivePlaceholderInput: 'লাইভ অনুবাদ শুরু করে মাইক্রোফোনে কথা বলুন...',
    aiLivePlaceholderOutput: 'অনূদিত টেক্সট ও অডিও এখানে রিয়েল-টাইমে চলবে।',
    aiCopiedNotice: 'ক্লিপবোর্ডে কপি হয়েছে।',
    aiCopyBtn: 'কপি',
    aiToolConnectionError: 'লাইভ Gemini সেশনের সাথে সংযোগ বিচ্ছিন্ন হয়েছে।',
    aiMicPermissionError: 'লাইভ অডিওর জন্য মাইক্রোফোন অনুমতি প্রয়োজন।',
    aiDocDropPrompt: 'এখানে ফাইল ছেড়ে দিন অথবা ব্রাউজ করুন',
    aiDocClickReplace: 'অন্য ফাইল বেছে নিতে ট্যাপ করুন',
    aiDocFormatsHint: 'PDF (.pdf), Word (.docx), Excel (.xlsx), এবং PowerPoint (.pptx) সমর্থিত',
    aiDocUnsupportedFile: 'সমর্থিত ফাইল নয়। .pdf, .docx, .xlsx বা .pptx ফাইল বেছে নিন।',
    aiDocSelectFirst: 'প্রথমে একটি PDF, Word, Excel বা PowerPoint ফাইল আপলোড করুন।',
    aiDocSummarizeBtn: 'মূল সারসংক্ষেপ',
    aiDocExtractBtn: 'স্ট্রাকচার্ড ডেটা বের করুন',
    aiDocQaBtn: 'প্রশ্ন করুন',
    aiDocAnalyzing: 'ডকুমেন্ট বিশ্লেষণ করা হচ্ছে...',
    aiDocSummaryTitle: 'মূল সারসংক্ষেপ',
    aiDocKeyMetrics: 'গুরুত্বপূর্ণ তথ্য',
    aiDocExtractedRecords: 'সংগৃহীত বিবরণ',
    aiDocActionItems: 'করণীয় তালিকা',
    aiDocEntities: 'উল্লেখিত নাম ও তারিখ',
    aiDocSampleQ1: 'মূল বিষয়বস্তু কী?',
    aiDocSampleQ2: 'সব গুরুত্বপূর্ণ সংখ্যা, তারিখ ও পরিমাণ তালিকাভুক্ত করুন।',
    aiDocSampleQ3: 'কী কী ঝুঁকি বা পরবর্তী ধাপ উল্লেখ আছে?',
    aiDocAskPlaceholder: 'এই ফাইল সম্পর্কে যেকোনো প্রশ্ন করুন...',
    aiAskBtn: 'জিজ্ঞাসা করুন',
    aiTranscribeLiveTab: 'লাইভ মাইক',
    aiTranscribeFileTab: 'আপলোড / রেকর্ড',
    aiSpokenLanguageLabel: 'বলার ভাষা',
    aiStartTranscribeBtn: 'লাইভ ট্রান্সক্রিপ্ট শুরু',
    aiUploadAudioBtn: 'অডিও ফাইল আপলোড',
    aiRecordClipBtn: 'ক্লিপ রেকর্ড করুন',
    aiStopRecordBtn: 'রেকর্ড থামান',
    aiTranscribeBtn: 'ট্রান্সক্রাইব করুন',
    aiTranscribing: 'অডিও টেক্সটে রূপান্তর হচ্ছে...',
    aiLanguageHintPlaceholder: 'ঐচ্ছিক ভাষার ইঙ্গিত (যেমন: বাংলা, English)',
    aiTimestampsOption: 'স্পিকার ও টাইমস্ট্যাম্প যোগ করুন',
    aiTranscriptOutputLabel: 'ট্রান্সক্রিপ্ট',
    aiTranscriptLivePlaceholder: 'লাইভ ট্রান্সক্রিপ্ট শুরু করে কথা বলুন...',
    aiTranscriptFilePlaceholder: 'অডিও ফাইল (.mp3, .wav, .m4a, .webm) আপলোড বা রেকর্ড করুন।',

    myAppsTitle: 'আমার অ্যাপ',
    addAppBtn: 'অ্যাপ যোগ করুন',
    emptyMyAppsTitle: 'এখনো কোনো অ্যাপ নেই',
    emptyMyAppsBody: 'যেকোনো ওয়েবসাইটের লিংক ও নাম দিলে এর মূল লোগোসহ ফুল স্ক্রিন আইকন হয়ে যাবে।',
    appNameLabel: 'অ্যাপের নাম',
    appNamePlaceholder: 'যেমন: সংবাদ, নোটস, ড্রাইভ',
    appUrlLabel: 'ওয়েবসাইট লিংক',
    appUrlPlaceholder: 'https://example.com',
    appColorLabel: 'বিকল্প রঙ',
    fetchingLogo: 'মূল লোগো আনা হচ্ছে...',
    saveApp: 'সেভ করুন',
    editAppTitle: 'অ্যাপ সম্পাদনা',
    addAppModalTitle: 'নতুন ওয়েব অ্যাপ',
    editAction: 'সম্পাদনা',
    deleteAction: 'মুছুন',
    addToHomeScreen: 'হোম স্ক্রিনে যোগ করুন',
    deleteAppTitle: 'অ্যাপ মুছবেন?',
    deleteAppBody: 'এই শর্টকাট আইকনটি আমার অ্যাপ থেকে মুছে যাবে।',
    homeScreenInstructionsTitle: 'হোম স্ক্রিনে যোগ করার নিয়ম',
    homeScreenInstructionsBody: 'অ্যান্ড্রয়েডের Chrome ব্রাউজারে মেনু (তিন ডট) খুলে "Add to Home screen" চাপুন। আইফোনে Share চেপে "Add to Home Screen" দিন।',
    openInBrowserTab: 'নতুন ট্যাবে খুলুন',
    webViewBlockedNote: 'এই ওয়েবসাইট এমবেড ফ্রেম আটকে রাখে। নেটিভ অ্যান্ড্রয়েড অ্যাপে এটি সরাসরি WebView-তে খুলবে।',
    webViewExit: 'বের হন',
    webViewReload: 'রিলোড',
    webViewMenuHint: 'সম্পাদনা, পিন বা মুছতে আইকনে চেপে ধরুন অথবা মেনু চাপুন।',

    notebookTitle: 'নোটবুক',
    notebookSubtitle: 'Google Keep-এর মতো দ্রুত নোট, চেকলিস্ট, পিন ও রঙিন কার্ড — আপনার Google ক্লাউডে সেভ থাকে।',
    noteTakePlaceholder: 'নোট লিখুন...',
    noteTitlePlaceholder: 'শিরোনাম',
    noteBodyPlaceholder: 'নোট লিখুন...',
    noteNewChecklist: 'নতুন চেকলিস্ট',
    noteAddListItem: 'তালিকার আইটেম',
    noteChecklistToggle: 'চেকবক্স দেখান',
    noteTextModeToggle: 'সাধারণ নোট করুন',
    notePin: 'নোট পিন করুন',
    noteUnpin: 'আনপিন করুন',
    noteArchive: 'আর্কাইভ',
    noteUnarchive: 'আর্কাইভ থেকে ফিরান',
    noteCopy: 'কপি',
    noteCopied: 'নোট কপি হয়েছে',
    noteColorLabel: 'রঙ',
    noteLabelsPlaceholder: 'লেবেল যোগ করুন...',
    noteAddLabel: 'যোগ',
    noteTabNotes: 'নোট',
    noteTabPinned: 'পিন করা',
    noteTabChecklists: 'চেকলিস্ট',
    noteTabArchive: 'আর্কাইভ',
    noteSearchPlaceholder: 'আপনার নোট খুঁজুন',
    notePinnedHeading: 'পিন করা',
    noteOthersHeading: 'অন্যান্য',
    noteGridView: 'গ্রিড ভিউ',
    noteListView: 'তালিকা ভিউ',
    noteEmptyTitle: 'আপনার যোগ করা নোট এখানে দেখা যাবে',
    noteEmptyBody: 'উপরের "নোট লিখুন..." বক্সে চাপ দিয়ে দ্রুত নোট বা চেকলিস্ট তৈরি করুন।',
    noteArchiveEmptyTitle: 'আর্কাইভ করা নোট এখানে থাকবে',
    noteArchiveEmptyBody: 'মুছে না ফেলে নোট গুছিয়ে রাখতে আর্কাইভ ব্যবহার করুন।',
    noteDeleteTitle: 'নোট মুছবেন?',
    noteDeleteBody: 'এই নোটটি এই ডিভাইস ও আপনার ক্লাউড অ্যাকাউন্ট থেকে স্থায়ীভাবে মুছে যাবে।',
    noteEditedAt: 'সম্পাদিত',
    noteCloseAndSave: 'সেভ ও বন্ধ',
    noteCompletedCount: 'সম্পন্ন',
    noteAllLabels: 'সব লেবেল',

    settingsTitle: 'সেটিংস',
    sectionGeneral: 'সাধারণ',
    languageLabel: 'ভাষা',
    languageEnglish: 'English',
    languageBengali: 'বাংলা',
    themeLabel: 'থিম',
    themeSystem: 'সিস্টেম',
    themeLight: 'লাইট',
    themeDark: 'ডার্ক (কালো)',
    defaultQualityLabel: 'ডিফল্ট কোয়ালিটি',
    defaultQualityHint: 'ডাউনলোডের জন্য আগে থেকে নির্বাচিত কোয়ালিটি।',
    sectionDownloads: 'ডাউনলোড',
    downloadFolderLabel: 'ডাউনলোড ফোল্ডার',
    downloadFolderBrowserNote: 'অ্যান্ড্রয়েড অ্যাপ এই ফোল্ডার ব্যবহার করবে; ব্রাউজারে ডিফল্ট Downloads ফোল্ডারে সেভ হয়।',
    wifiOnlyLabel: 'শুধু ওয়াই-ফাই',
    wifiOnlyHint: 'মোবাইল ডেটায় নতুন ডাউনলোড বন্ধ রাখুন।',
    wifiOnlyUnavailableNote: 'এই ব্রাউজার নেটওয়ার্কের ধরন জানায় না।',
    simultaneousLabel: 'একসাথে ডাউনলোড',
    simultaneousHint: 'সর্বোচ্চ সমান্তরাল ডাউনলোড সংখ্যা (১–৩)।',
    notificationsLabel: 'নোটিফিকেশন',
    notificationsHint: 'ডাউনলোড শেষ হলে নোটিফিকেশন দিন।',
    notificationsBlockedNote: 'ব্রাউজার সেটিংস থেকে নোটিফিকেশন বন্ধ আছে।',
    sectionData: 'স্টোরেজ ও গোপনীয়তা',
    clearWebDataLabel: 'লোকাল ক্যাশ মুছুন',
    clearWebDataHint: 'এই ডিভাইসের ক্যাশ মুছবে। ক্লাউডের রেকর্ড নিরাপদ থাকবে।',
    clearWebDataConfirmTitle: 'লোকাল ক্যাশ মুছবেন?',
    clearWebDataConfirmBody: 'এই ডিভাইসে জমা থাকা ফাইল ক্যাশ মুছে যাবে, কিন্তু Google অ্যাকাউন্টে থাকা ডাউনলোড রেকর্ড ও অ্যাপ তালিকা মুছবে না।',
    clearWebDataAction: 'ক্যাশ মুছুন',
    dataClearedNotice: 'লোকাল ক্যাশ মুছে ফেলা হয়েছে। ক্লাউড রেকর্ড নিরাপদ আছে।',
    sectionAbout: 'সম্পর্কে',
    versionLabel: 'সংস্করণ',
    versionValue: '1.0.0',
    phaseLabel: 'রিলিজ',
    phaseValue: 'ফাইনাল',
    localOnlyNote: 'ব্যক্তিগত সহায়ক অ্যাপ। কোনো বিজ্ঞাপন বা ট্র্যাকিং নেই।',
    androidSourceTitle: 'নেটিভ অ্যান্ড্রয়েড প্রজেক্ট (Kotlin + Compose)',
    androidSourceHint: 'AI Hub, true black ডার্ক থিম, ট্রান্সপারেন্ট বটম বার, Room, OkHttp, WebView ও এডিট করা রোবট আইকনসহ GitHub-রেডি সোর্স কোড।',
    downloadAndroidZip: 'অ্যান্ড্রয়েড সোর্স ডাউনলোড (.zip)',
    androidZipPreparing: 'জিপ তৈরি হচ্ছে...',
    androidZipError: 'এই মুহূর্তে জিপ তৈরি করা যায়নি।',
    folderDialogTitle: 'ডাউনলোড ফোল্ডারের নাম',
    folderInputLabel: 'ফোল্ডার',
    folderSaveBtn: 'সেভ করুন',
    githubUpdatesTitle: 'GitHub থেকে সরাসরি APK ডাউনলোড ও আপডেট',
    githubUpdatesHint: 'Android Studio ছাড়াই GitHub Actions অটোমেটিক APK বানিয়ে দেয়। একবার রিপোর নাম সেভ করলে এখান থেকেই সরাসরি সর্বশেষ APK ডাউনলোড ও আপডেট চেক করতে পারবেন।',
    githubRepoLabel: 'GitHub রিপোজিটরি (owner/repo বা লিংক)',
    githubRepoPlaceholder: 'username/my-helper',
    githubSaveRepo: 'সেভ করুন',
    githubCheckUpdate: 'আপডেট চেক',
    githubChecking: 'চেক হচ্ছে...',
    githubDownloadApk: 'সর্বশেষ APK ডাউনলোড',
    githubUpToDate: 'সর্বশেষ ভার্সন রেডি',
    githubUpdateFound: 'নতুন ভার্সন পাওয়া গেছে',
    githubInvalidRepo: 'সঠিক GitHub রিপোর নাম দিন, যেমন: username/my-helper',
    githubCheckFailed: 'এই মুহূর্তে GitHub থেকে তথ্য আনা যায়নি।',
    githubNoReleaseYet: 'এখনো কোনো APK Release তৈরি হয়নি। GitHub → Actions থেকে একবার বিল্ড চালু করুন।',
    allToolsHeading: 'টুলস',
    toolMyAppsDesc: 'অ্যাপ যোগ, ওপেন ও হোম স্ক্রিনে পিন',
    toolLiveTranslatorDesc: 'লাইভ ট্রান্সলেটর ও অডিও ট্রান্সক্রিপ্ট',
    toolDownloadsDesc: 'লিংক পেস্ট ও ডাউনলোড',
    toolAiHubDesc: 'AI শর্টকাট ও স্টুডিও',
    toolNotesDesc: 'দ্রুত নোট ও চেকলিস্ট',
    toolVpnDesc: 'নিরাপদ VPN ও সার্ভার',
    toolCheckUpdates: 'আপডেট চেক',
    toolCheckUpdatesDesc: 'ভার্সন ও রিলিজ নোটস',
    toolSettingsDesc: 'ভাষা, লাইট/ডার্ক ও রিপো',
    updateDialogTitle: 'নতুন আপডেট এসেছে',
    updateLater: 'পরে',
    updateReleaseNotes: 'রিলিজ নোটস (কী কী পরিবর্তন হয়েছে)',
    updateNoNotes: 'নতুন উন্নতি ও বাগ ফিক্স যুক্ত হয়েছে।',
  },
};
