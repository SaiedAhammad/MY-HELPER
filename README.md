# My Helper (`মাই হেলপার`)

Personal all-purpose helper app featuring direct file/image downloads with quality scaling (`Original`, `8K`, `4K`, `1080p`, `720p`, `480p`, `Audio`), an AI Hub with real main logos & custom `+ Add AI`, a full-screen Web App launcher, Bengali & English switching, System/Light/True-Black Dark themes, Google Sign-In with Cloud Firestore sync, and **automatic GitHub APK builds** (no Android Studio needed).

## Direct APK Download & Updates via GitHub (No Android Studio Needed)

This repository includes `.github/workflows/build-android-apk.yml`.

1. **Push this project to your GitHub repo** (use the **GitHub** button in AI Studio).
2. On GitHub, open the **Actions** tab → **Build & Release Android APK** runs automatically (or click **Run workflow** anytime).
3. In ~3–5 minutes, GitHub automatically publishes the installable APK under **Releases → Latest**:
   ```
   https://github.com/<your-username>/<your-repo>/releases/latest/download/MyHelper-latest.apk
   ```
4. Open that link on your Android phone (or share it with 1–2 family members) to download and install directly.
5. **Future updates**: Whenever you update this app and push to `main` (or push a tag like `v1.0.2`), GitHub builds a brand-new `MyHelper-latest.apk` automatically. Inside the app (**Settings → GitHub APK Updates**), tap **Check for updates** → **Download latest APK**.

> Optional smooth in-place updates: If you want new APKs to install directly over the old APK without uninstalling first, add GitHub repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`. Without secrets, GitHub builds a ready-to-install debug APK immediately.

## Project Structure
- `.github/workflows/build-android-apk.yml` — Automated cloud APK build & GitHub Release publisher
- `android-project/` — Single-activity, single-module Kotlin / Jetpack Compose / Material 3 Android app (with edited robot icon embedded and built-in GitHub update checker)
- `src/` — React + TypeScript + Tailwind CSS v4 web app
- `server.ts` — Express server with SSRF-protected download proxy, `/api/site-icon`, and `/api/android-project.zip`
- `firestore.rules` & `firebase-blueprint.json` — Owner-scoped Firestore rules & schema

## Environment Variables
Copy `.env.example` to `.env` if needed for web deployment:
```bash
GEMINI_API_KEY="MY_GEMINI_API_KEY"
APP_URL="MY_APP_URL"
```

## Notes
- Review and customize `firestore.rules` before sharing the web app broadly.
