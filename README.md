# My Helper

Personal all-purpose helper app featuring direct file/image downloads with quality scaling (`Original`, `8K`, `4K`, `1080p`, `720p`, `480p`, `Audio`), an AI Hub (`ChatGPT`, `Claude`, `Perplexity`, `Gemini`, `NotebookLM`), a full-screen Web App launcher with automatic logo fetching, Bengali & English switching, System/Light/True-Black Dark themes, Google Sign-In with Cloud Firestore sync, and a downloadable native Android Studio project (`Kotlin + Jetpack Compose + Material 3`).

## Features
- **Google Sign-In & Cloud Persistence**: Syncs your profile, preferences, AI Hub sessions, My Apps shortcuts, and download history to Cloud Firestore so records survive clearing local storage or reinstalling.
- **Direct Downloader**: Streaming Express proxy with SSRF protection, HTTP Range pause/resume, live speed, concurrent download queue (1–3), search/filter, preview, save, share, and resolution scaling for images.
- **AI Hub**: One-click launchers for ChatGPT, Claude, Perplexity, Gemini, and NotebookLM with per-service session status and logout controls.
- **My Apps**: Automatically fetches high-resolution website main logos via `/api/site-icon` and opens shortcuts in a full-screen view with edit/delete/home-screen instructions.
- **Themes & Navigation**: Crystal-transparent floating pill bottom bar (Home, Downloads, AI Hub, My Apps), top hamburger menu drawer (Tools & Settings), Light / System (deep navy) / Dark (true black `#000000` with white text).
- **Native Android Source**: Located in `/android-project/` and downloadable inside the app at **Settings → About → Download Android Source (.zip)**.

## Project Structure
- `src/` — React + TypeScript + Tailwind CSS v4 frontend
  - `src/firebase/` — Firebase SDK config, Auth persistence, Firestore sync helpers
  - `src/features/home/` — Clean Home screen, quality selector, circular tick-mark Download button
  - `src/features/downloads/` — Active & finished download manager with cloud history restore
  - `src/features/aihub/` — One-click AI Hub
  - `src/features/myapps/` — Website shortcut manager + full-screen WebView launcher
  - `src/features/settings/` — Language (EN/BN), theme, default quality, limits, export
- `server.ts` — Express server with SSRF-protected download proxy, `/api/site-icon`, and `/api/android-project.zip`
- `firestore.rules` & `firebase-blueprint.json` — Hardened owner-scoped Firestore rules & schema
- `android-project/` — Single-activity, single-module Kotlin / Jetpack Compose / Material 3 source

## Environment Variables
Copy `.env.example` to `.env` if needed for deployment:
```bash
GEMINI_API_KEY="MY_GEMINI_API_KEY"
APP_URL="MY_APP_URL"
```

## Scripts
```bash
npm install
npm run dev      # Starts Express + Vite middleware on port 3000
npm run lint     # TypeScript type-check (tsc --noEmit)
npm run build    # Production Vite build
npm start        # Runs server.ts
```

## Notes
- In web browsers, DRM-protected or streaming sites (like YouTube) require native `yt-dlp + ffmpeg` inside the Android app, and AI services open in the browser to preserve secure logins.
- Review and customize `firestore.rules` before sharing the app broadly.
