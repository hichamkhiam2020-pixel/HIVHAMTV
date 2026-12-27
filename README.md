# HICHAMTV

Original Android / Android TV player for M3U, M3U8 and Xtream Codes sources. Developer: Hicham KM.
The app ships with no channels. Use only sources you have the right to use.

## بناء APK عبر GitHub

1. أنشئ مستودعاً جديداً (يستحسن Private) في GitHub.
2. فك ضغط الملف، وارفع **محتويات** مجلد HICHAMTV إلى جذر المستودع، بما فيها مجلد `.github`.
3. افتح تبويب **Actions**، واختر **Build APK**، ثم **Run workflow**.
4. عند ظهور العلامة الخضراء، نزّل `HICHAMTV-debug-apk` من قسم **Artifacts**.
5. إذا ظهرت علامة حمراء، انسخ أول أسطر الخطأ (التي تبدأ بـ `e:` أو `What went wrong`).

## Build locally

Android Studio (JDK 17+, Android SDK 35), or:

    ./gradlew testDebugUnitTest assembleDebug

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Notes

- Sign-in means the account of your M3U / Xtream provider; there is no HICHAMTV server.
- Accounts are stored encrypted (AES-GCM, Android Keystore). Favorites are stored as hashes.
- HTTP sources are allowed; over HTTP the username and password travel unencrypted.
- Country and type are guessed from playlist names and groups, so some channels may be unclassified.
- Debug APK is for testing. A release APK needs your own signing key.

Third-party libraries (AndroidX, Compose, Media3, Kotlin, coroutines, Coil, OkHttp, Okio) are Apache 2.0.
