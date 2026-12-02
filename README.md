# Voice Expenses 2.2 (Android)
Say "100 rs on petrol" -> saved with date, time and category. Daily + monthly totals. Offline, no login.

## Build the APK (no Android Studio needed)
1. Upload this whole folder to your GitHub repo (replace the old files, keep the .github folder and app/debug.keystore).
2. Actions -> "Build APK" -> run (also runs on every push).
3. Download the "voice-expenses-apk" artifact, unzip, install app-debug.apk.

NOTE: v2 uses a fixed signing key, so the FIRST install needs the old v1 app uninstalled.
After that, every new build installs over the top and keeps your data.

## Voice tips
"100 rs on petrol" · "spent 250 on groceries" · "two hundred rupees on lunch yesterday" · "50 tea 2 days ago"

## Use
Widget: long-press home screen -> Widgets -> Voice Expenses. Tap it to speak, tap + to add by typing.
In the app: tap any entry to edit/delete, tap the date to jump, tap a day in Monthly to open it.
