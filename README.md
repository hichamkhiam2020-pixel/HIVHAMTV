# HICHAMTV
Android IPTV player (Kotlin, Compose, Media3) by Hicham KM. Arabic, French, English.

## Build on GitHub
Actions → **Build HICHAMTV** → Run workflow (branch `hichamtv`). Download `app-debug` from the run page.
Tick *release* for a release APK. To sign it with your own key add the secrets
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; without them it uses the debug key.

## Build locally
Open in Android Studio, or run `./gradlew assembleDebug` (JDK 17, Android SDK 35).

## Content
The app hosts nothing. Sources are listed in `data/Sources.kt`. Check the rights for your country before distributing.
