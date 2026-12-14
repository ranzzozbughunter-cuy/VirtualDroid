# VirtualDroid Architecture (Boundary 2: App-Level Sandbox + Isolated Chromium Browser)

## 1. Selected Architecture
VirtualDroid uses an **App-Level Guest Sandbox** with **Process-Isolated Runtime (`:guest_runtime`)** and an **Isolated Chromium WebView Browser**:
- **Host Safety First**: No `QUERY_ALL_PACKAGES` permission and no background scanning of Host applications.
- **Manual Installation Only**: APKs are installed strictly via user action—either through the Android file picker (`ACTION_OPEN_DOCUMENT`) or downloaded manually via the built-in Guest Chromium Browser.
- **Process Isolation**: `GuestHostActivity` runs in `android:process=":guest_runtime"`, containing DEX loading failures or Guest uncaught exceptions away from the Host UI process.
- **Storage Isolation**: All Guest APKs, app data, cache, downloads, and backups live under `files/guest/<guest_id>/`. `GuestContextWrapper` redirects `filesDir`, `cacheDir`, `getDir()`, `getDatabasePath()`, and `getSharedPreferences()` into the package's sandbox directory.

## 2. Chromium Guest Browser Isolation
- Uses Android's Chromium-backed `WebView` with `WebView.setDataDirectorySuffix("guest_browser")` (API 28+), keeping cookies, DOM storage, and cache isolated.
- Enforces `allowFileAccess = false`, `allowContentAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, and SafeBrowsing (`androidx.webkit`).
- Downloads go directly into `files/guest/<guest_id>/downloads/` for manual validation via `GuestInstallationValidator`.

## 3. Known Technical Boundaries
- **Google Play Store (`Phonesky.apk`) & GMS**: Cannot run inside an unprivileged app-level sandbox because Play Store requires `INSTALL_PACKAGES`, matching Google-signed GMS Core, and Play Integrity / CTS device certification. `GuestInstallationValidator` explicitly detects and rejects privileged system/GMS packages.
- **Third-Party Activities**: Android's `ActivityThread` requires Activity classes to be registered in the OS-installed manifest; `GuestRuntimeEngine` loads and inspects DEX bytecode safely in `:guest_runtime` and clearly reports OS boundary limits rather than faking execution.
