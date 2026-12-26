# GH7ST CLOUD 0.6.0

A native Android file hub with local storage, Supabase Storage and the official TeraBox Open Platform integration.

## Build APK
1. Open the repository Actions tab.
2. Select Build GH7ST CLOUD APK.
3. Open the latest successful run.
4. Download the GH7ST-CLOUD-debug-apk artifact and extract app-debug.apk.

The workflow uses Java 17, Android SDK 35, and Gradle 8.9.

## Features in v0.6.0
- Refreshed electric-blue visual system, adaptive cloud/upload launcher icon, and animated navigation.
- Local file browser with search, sorting, hidden-file visibility, folder creation, rename, delete, open, share, and import.
- Supabase Auth and private Supabase Storage transfers.
- Official TeraBox Open Platform OAuth sign-in, file browsing, chunked upload and download.
- TeraBox access tokens stored with Android Keystore-backed AES-GCM encryption.
- Transfer activity history, dark/light themes and configurable interface preferences.

The app does not access protected Android app-private folders such as other apps' Android/data directories. It does not require root.

## Supabase setup
1. Create a Supabase project.
2. In Storage, create a private bucket named gh7st-cloud.
3. Open SQL Editor and run supabase/storage_policies.sql.
4. In Project Settings → API, copy the Project URL and the publishable key (or legacy anon key).
5. In GH7ST CLOUD open Settings → Supabase, enter the Project URL, public key, and bucket name, then save.
6. Open Cloud → Supabase and create an account or sign in. If email confirmation is enabled, confirm the email before signing in.

Never put a service_role or secret key in the Android app or GitHub repository.

## TeraBox official integration setup
TeraBox requires an approved Open Platform application. A personal TeraBox login by itself does not provide an application Client ID, Client Secret or Private Secret. Request the app credentials through TeraBox's official integration program first.

1. Deploy the Supabase Edge Function in supabase/functions/terabox-auth.
2. Add the approved credentials as Supabase Function secrets: TERABOX_CLIENT_ID, TERABOX_CLIENT_SECRET, and TERABOX_PRIVATE_SECRET.
3. Deploy the function with the Supabase CLI: supabase functions deploy terabox-auth.
5. In GH7ST CLOUD → Settings → TeraBox, enter the matching Client ID.
6. Sign in to your Supabase account, open Cloud → TeraBox and press Connect TeraBox.
7. Complete the TeraBox authorization in the browser. The registered Android callback is gh7stcloud://teraboxOauth.

The Edge Function checks the signed-in Supabase user and exchanges the one-time TeraBox code on the server. The TeraBox Client Secret and Private Secret are never bundled in the APK. Do not paste those secrets into app settings, chat, or source files.

TeraBox access tokens last about 2 days and refresh tokens about 30 days. GH7ST CLOUD refreshes access automatically and rotates the one-use refresh token; reconnect after the refresh token itself expires. The TeraBox app folder must use the namespace assigned by TeraBox, in the form `/From: Other Device/App Name - Assigned App ID/`. Replace the APP_ID placeholder in Settings → TeraBox with the exact App ID TeraBox issued; do not guess this value.

## Known limits
- TeraBox Open Platform access is available only after TeraBox approves the app and issues credentials. This repository cannot manufacture those credentials or bypass provider approval.
- TeraBox account/API behavior and availability are controlled by TeraBox; the integration must be tested with an approved developer account.
- Supabase and TeraBox transfers are manual. Background sync, file conflict resolution, and multi-provider replication are not enabled.
- Supabase cloud listing currently shows the first 100 objects.
- The debug build is for testing/sideloading, not a Play Store release.
- Android may restrict protected system directories even when all-files access is granted.
