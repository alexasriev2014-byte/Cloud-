# GH7ST CLOUD

A native Android file hub with local storage tools and a Supabase Storage connection.

## Build APK

1. Open the repository **Actions** tab.
2. Select **Build GH7ST CLOUD APK**.
3. Open the latest successful run.
4. Download the GH7ST-CLOUD-debug-apk artifact and extract app-debug.apk.

The workflow uses Java 17, Android SDK 35, and Gradle 8.9.

## Features in v0.5.0

- Native Jetpack Compose interface with dark/light themes and animated navigation.
- Local file browser with search, sorting, hidden-file visibility, folder creation, rename, delete, open, share, and import.
- Android all-files access for shared storage such as Download, DCIM, Documents, Pictures, Movies, and Music.
- Supabase Auth email/password sign-up and sign-in.
- Supabase Storage upload and download, plus cloud object listing.
- Access/refresh tokens encrypted using Android Keystore-backed AES-GCM.
- Transfer activity history and configurable interface preferences.

The app does not access protected Android app-private folders such as other apps' Android/data directories. It does not require root.

## Configure Supabase

The app needs your own Supabase project. The repository intentionally contains no project credentials.

1. Create a Supabase project.
2. In Storage, create a private bucket named gh7st-cloud.
3. Open SQL Editor and run supabase/storage_policies.sql.
4. In Project Settings → API, copy the Project URL and the publishable key (or legacy anon key).
5. In GH7ST CLOUD open Settings → Supabase, enter the Project URL, public key, and bucket name, then save.
6. Open Cloud, create an account or sign in. If email confirmation is enabled, confirm the email before signing in.

The Storage policies isolate objects by the authenticated user's ID. Files are uploaded below that user's own folder.

**Never put a service_role or secret key in the Android app or GitHub repository.** The app only uses a publishable/anon key plus the signed-in user's session. Do not make the bucket public.

## Important limitations

- This version supports manual file operations and manual cloud transfers. Automatic background sync, conflict resolution, multi-provider replication, and scheduled rules are not implemented yet.
- The cloud browser currently displays up to 100 objects per refresh.
- In-app upload is currently limited to 50 MB per file.
- The debug build is for testing/sideloading, not a Play Store release.
- Android may restrict protected system directories even when all-files access is granted.
