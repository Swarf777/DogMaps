# DogWalk Map: Android

Kotlin 2.0 · Jetpack Compose (Material 3) · Google Maps Compose · Room · Fused Location · OkHttp · minSdk 26 (Android 8.0)

```
android/
├── app/src/main/java/com/dogwalkmap/app/
│   ├── DogWalkApp.kt / MainActivity.kt   app entry + dependency container
│   ├── data/          Room entities (Walk, WalkPoint, PlaceNote, DogContact), DAOs, database
│   ├── location/      WalkTrackingService (foreground GPS recording), GeoUtils
│   ├── claude/        ClaudeClient (Messages API), SettingsStore (encrypted key)
│   └── ui/            Map, Walks, Notes, Contacts (+ editor), Ask Claude, Settings screens
├── app/src/test/          JVM unit tests (GeoUtils, ClaudeClient against a mock server)
├── app/src/androidTest/   instrumented Room database tests
├── store/icon-512.png     Play Store listing icon
└── local.properties.example
```

## 1. One-time setup (Ubuntu)

Eclipse no longer supports Android development (Google retired the ADT plugin years ago). Use **Android Studio**, which is free and also built on the IntelliJ platform.

```bash
sudo snap install android-studio --classic     # or download the .tar.gz from developer.android.com/studio
android-studio
```

The setup wizard installs the Android SDK, platform tools, an emulator and a bundled JDK 17. To use KVM acceleration for the emulator, run `sudo apt install qemu-kvm && sudo adduser $USER kvm`, then log out and back in.

### Google Maps API key

1. Go to [console.cloud.google.com](https://console.cloud.google.com/). Create a project, then open **APIs & Services → Library** and enable **Maps SDK for Android**.
2. Open **APIs & Services → Credentials** and choose **Create credentials → API key**.
3. Restrict the key. Under **Application restrictions**, choose **Android apps** and add the package `com.dogwalkmap.app` with your SHA-1 fingerprints:
   - Debug: `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`
   - Release: add the **App signing key** SHA-1 shown in Play Console under *Test and release → App integrity* after your first upload.
   Under **API restrictions**, allow only *Maps SDK for Android*.
4. `cp local.properties.example local.properties`, then set `MAPS_API_KEY=...`. Android Studio fills in `sdk.dir` automatically.

Google Maps Platform asks for a billing account. Mobile *Maps SDK* map loads are free of charge, but you should still set a budget alert.

## 2. Build and run

Use **Android Studio → Open → `DogWalkMap/android`** and let Gradle sync. The first sync downloads Gradle 8.11.1 and all dependencies. Choose a device and press ▶.

- On an emulator, use a system image with **Google Play** (Pixel 8, API 35), or Maps will not render.
- To simulate a walk on the emulator, open **⋮ Extended controls → Location → Routes**, pick two points, and press *Play route*.

From the command line:

```bash
cd DogWalkMap/android
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # installs on the connected device/emulator
```

When Android Studio offers to upgrade AGP or dependencies (Upgrade Assistant), accepting is fine. The versions are pinned in `gradle/libs.versions.toml`.

**If you see a blank grey map**, the key is missing or not authorized for this package and SHA-1. Check Logcat for `Authorization failure`.

## 3. Test

```bash
./gradlew test                    # JVM unit tests: GeoUtils + ClaudeClient (MockWebServer, no real API calls)
./gradlew connectedAndroidTest    # Room DB tests on a running emulator/device
./gradlew lint                    # → app/build/reports/lint-results-debug.html
```

Manual checklist before release:

- [ ] When you first launch, the app asks for location permission, and the map jumps to your position.
- [ ] Street, Satellite and Hybrid all render.
- [ ] Start a walk and lock the screen for a few minutes. The notification is present, and the red line and distance keep growing. Finish the walk, and it appears in the Walks tab. The map button shows the route in blue.
- [ ] Long-pressing the map opens a new note, and so does the pin button at the + crosshair. You can edit and delete it from the marker's info window or from the Notes tab.
- [ ] Add a contact, pin it at the map center, and check that Call, Directions and Website open the right apps.
- [ ] Ask Claude without a key and check the Settings prompt. With a key, check the consent dialog, then the answer, then save it as a note. Toggle web search on and check that sources appear.
- [ ] Rotate the screen and use dark mode.

## 4. Release build

Create an **upload key** once, and keep it backed up and private:

```bash
keytool -genkeypair -v -keystore ~/keys/dogwalkmap-upload.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Add `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` to `local.properties`, then run:

```bash
./gradlew bundleRelease
# → app/build/outputs/bundle/release/app-release.aab   (this is what you upload to Play)
```

Increase `versionCode` (and usually `versionName`) in `app/build.gradle.kts` for every upload.

**Target API level:** Google Play raises the required `targetSdk` every year, usually in August. This project targets API 35. Before you submit, check [the current requirement](https://developer.android.com/google/play/requirements/target-sdk). If it's higher, bump `compileSdk` and `targetSdk` and let the Upgrade Assistant update AGP.

## 5. Submit to Google Play

1. **Developer account.** Sign up at [play.google.com/console](https://play.google.com/console) for a one-time $25 fee and complete identity verification. **New personal accounts must run a closed test with at least 12 testers for 14 days** before production access is granted. Plan for that.
2. **Create the app.** Use *Create app* and set name, language, App vs Game, and Free.
3. **App signing.** Accept Play App Signing (the default). Upload `app-release.aab` to the **Internal testing** track first.
4. **Policy forms** are under *Policy → App content*:
   - **Privacy policy URL.** Host `docs/PRIVACY_POLICY_TEMPLATE.md` after you fill it in.
   - **Data safety.** Declare *Location (approximate & precise)*: collected, used for app functionality, processed on device, not shared. Declare *App activity → Other user-generated content* (questions sent to Anthropic): shared with a service provider for app functionality, not stored by you, and encrypted in transit. Declare no account creation and no ads.
   - **Foreground service permissions.** Declare `FOREGROUND_SERVICE_LOCATION`, choose the *user-initiated location tracking / fitness* use case, and attach a short screen recording of starting and finishing a walk.
   - Fill in **Content rating** (questionnaire), **Target audience** (13+ or 18+ is simplest), and Ads: No.
   - **Location permissions.** The app does *not* request background location, so the extra background-location review doesn't apply.
5. **Store listing.**
   - Short description of up to 80 characters and a full description.
   - App icon: `store/icon-512.png`.
   - Feature graphic: 1024×500.
   - At least two phone screenshots. Take them in the emulator with the camera icon.
6. **Testing → Closed testing.** Add your testers, then apply for production access after the 14-day window.
7. **Production.** Create a release, roll it out, and wait for review, which usually takes from a few hours to a few days.

For future updates, increase `versionCode`, run `./gradlew bundleRelease`, and upload to a track.
