# VirtualDroid Build & Device Compatibility Guide

## 1. Build Environment Requirements
Because the sandbox VM does not include Android SDK, Gradle, `javac`, or outbound Maven access, build the project on a workstation or CI runner with:
- **JDK**: 17 (`JAVA_HOME` pointing to JDK 17)
- **Android SDK**: Platform API 35 (`compileSdk = 35`, `minSdk = 28`), Build-Tools 35.0.0
- **Gradle**: 8.9 (via Android Studio or local `gradle` / `gradlew`)

## 2. Build & Test Commands
From the `VirtualDroid/` project root:

```bash
./gradlew clean
./gradlew test
./gradlew assembleDebug
```

Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`

To install and launch on a connected device/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.virtualdroid/.MainActivity
```

## 3. Device Compatibility
- **Minimum Android Version**: Android 9 (API 28) — required for `WebView.setDataDirectorySuffix` and `PackageInfo.longVersionCode` / `GET_SIGNING_CERTIFICATES`.
- **Target Android Version**: Android 15 (API 35).
- **Permissions**: Only `INTERNET` and `ACCESS_NETWORK_STATE`.
