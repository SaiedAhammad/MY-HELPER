import { DownloadQuality, LanguageCode } from '../types/app';

export interface StringResources {
  appName: string;
  splashSubtitle: string;
  navHome: string;
  navDownloads: string;
  navAiHub: string;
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
    vpnTitle: 'My Helper VPN',
    vpnSubtitle: '20+ live free public servers (.ovpn)',
    vpnWebHint: 'Download any .ovpn profile here, or connect directly inside the Android APK.',
    vpnMoreTools: 'More VPN Tools',
    qualityThumbnail: 'Thumbnail',
    vpnTitle: 'My Helper VPN',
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
  },
  bn: {
    appName: 'মাই হেলপার',
    splashSubtitle: 'ডাউনলোড, AI Hub ও ওয়েব অ্যাপ',
    navHome: 'হোম',
    navDownloads: 'ডাউনলোড',
    navAiHub: 'AI Hub',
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
    vpnTitle: 'My Helper VPN',
    vpnSubtitle: '২০+ ফ্রি পাবলিক সার্ভার (.ovpn)',
    vpnWebHint: 'এখান থেকে যেকোনো .ovpn ফাইল নামান, অথবা Android APK-এর ভেতরে সরাসরি কানেক্ট করুন।',
    vpnMoreTools: 'আরও VPN ফিচার',
    qualityThumbnail: 'থাম্বনেইল',
    vpnTitle: 'My Helper VPN',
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
  },
};
