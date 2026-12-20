# Zeeroz Tube

Android application source for package `com.zeeroz.tube`.

## Current first build
- Native Android Kotlin app with branded browser/search interface.
- Direct HTTP(S) file downloads through Android DownloadManager.
- System download notification and Downloads-folder destination.
- Back/forward/refresh controls.
- GitHub Actions builds a debug APK on every push to `main`.

## Build
Requires JDK 17, Android SDK platform 35, and Gradle 8.9+.
Run: `gradle assembleDebug`

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Scope and limitations
This initial build supports direct files offered by websites. It does not extract streams, convert media to MP3, bypass DRM, paywalls, or platform restrictions. Those capabilities are not implemented in this starter release. A signed release AAB requires a private signing key; never commit signing credentials to this repository.

Package: `com.zeeroz.tube`
