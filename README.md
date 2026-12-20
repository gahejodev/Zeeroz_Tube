# Zeeroz Tube

Branded Android browser and direct-media download manager. Package: `com.zeeroz.tube`.

## Included
- Native Android app shell with Zeeroz dark/mint identity.
- Built-in browser and search field.
- Direct URL download input for downloadable HTTP(S) files.
- WebView download handling for files explicitly offered by a website.
- Android DownloadManager queue, system notifications, and download history/status.
- Downloads are saved to the public Downloads folder.
- GitHub Actions debug APK build.

## Build
JDK 17, Android SDK 35, Android Gradle Plugin 8.7.3, Gradle 8.9.
Run `gradle assembleDebug`.
APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Important scope
This version downloads direct files that the source site makes available. It does not scrape or extract hidden streams, bypass DRM, paywalls, authentication, or platform restrictions. MP3 conversion, adaptive-stream quality selection, in-app playback, pause/resume controls, and full device testing are not implemented in this release.

A signed release APK/AAB requires a private signing key. Never commit signing credentials to this repository.
