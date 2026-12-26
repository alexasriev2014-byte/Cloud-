# GH7ST CLOUD

Personal Android cloud-storage project.

## Build APK automatically with GitHub Actions

1. Open the repository's **Actions** tab.
2. Select **Build GH7ST CLOUD APK**.
3. Press **Run workflow**.
4. When the run finishes successfully, open the run and download the `GH7ST-CLOUD-debug-apk` artifact.
5. Extract the artifact ZIP and install `app-debug.apk` on your Android phone.

The workflow uses Java 17, Android SDK platform 35, and Gradle 8.9 on GitHub-hosted runners.

## Current project status

This is an early app foundation. The current build contains the Android UI and local folder/file functionality. Cloud-provider integrations and end-to-end automatic cloud synchronization are not yet implemented.

Never upload API keys, passwords, or private cloud tokens to the repository.
