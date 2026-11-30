# DTE — Deutsch to English

Early Android development preview. Local German OCR, language identification and English translation from a selected test image. No external translation server. Model download requires internet. Images are not saved by DTE.

## Status
The Meta DAT 1.1.0 dependencies are declared, but glasses registration, camera streaming, native display output and foreground service are NOT implemented yet. This is not a working glasses translator. Short German signs may be rejected by language identification. No hardware testing has been performed.

## Build
JDK 17, Android SDK 36, Gradle 8.13: gradle :app:assembleDebug.

## Next integration
Use official Meta CameraAccess and DisplayAccess samples: https://github.com/meta/meta-wearables-dat-android/tree/main/samples
Register the app, request glasses camera permission, attach both capabilities after session STARTED, sample frames and send only English text. Test simultaneous camera/display and locked-phone operation before release. Never commit credentials.
