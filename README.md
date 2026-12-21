# Zeeroz Tube

Branded Android browser and direct-media download manager. Package: `com.zeeroz.tube`.

## Included in the current build
- Zeeroz dark/navy and mint interface.
- Built-in browser and web search.
- Direct HTTP(S) URL download for media and files that the source site offers.
- WebView download handling for website-provided file links.
- Android DownloadManager queue and system completion notifications.
- Android Share target for incoming text links and shared media files.
- Shared local media files are copied into Downloads/Zeeroz Tube on Android 10+.
- Download list with queued/running/completed/failed states.
- Cancel/remove active or failed downloads; open completed files with an installed app.
- Built-in HTML5 audio/video preview for direct media URLs.
- Files are saved to the public Downloads folder.
- GitHub Actions creates an installable debug APK on pushes to `main`.

## Build
JDK 17, Android SDK 35, Android Gradle Plugin 8.7.3, Gradle 8.9.
Run `gradle assembleDebug`.
APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Not included yet
- Automatic extraction from social-platform pages (not supported; platform downloads must be explicitly authorized by the source).
- Choosing adaptive stream quality/resolution.
- Converting video to MP3.
- Native advanced media player, background queue controls, and pause/resume for all sources.
- Signed release APK/AAB and real-device QA.

This app does not bypass DRM, paywalls, authentication, or platform restrictions. A signed release APK/AAB requires a private signing key. Never commit signing credentials to this repository.
