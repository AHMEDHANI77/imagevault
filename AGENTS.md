# Private photo vault (Android, Kotlin, Jetpack Compose)

## Libraries (Gradle version catalog, latest compatible stable)
Compose BOM, Material 3, Activity Compose, Navigation Compose,
Lifecycle (runtime-compose, viewmodel-compose, process),
Room + KSP, Coil Compose, AndroidX Biometric, Coroutines.
Do not use security-crypto.

## Security
- BiometricPrompt lock with device PIN fallback; relock on leaving.
- AES-256-GCM with Android Keystore; encrypted .vault files, thumbnails too.
- Decrypt in memory only; no Coil disk cache, no MediaStore.
- No INTERNET permission, no analytics.
- allowBackup=false and dataExtractionRules excluding everything.
- FLAG_SECURE.
- Share/export require biometric; warn that the copy is unencrypted.
- Share via FileProvider temp file; delete temp files on next launch.

## Workflow
Use the installed Android toolchain; do not download an SDK manually.
After each stage: build APK, fix errors, git commit.
