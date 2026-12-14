# DogWalk Map: iOS

Swift · SwiftUI · MapKit (iOS 17 SwiftUI Map) · SwiftData · CoreLocation · URLSession · iOS 17.0+

```
ios/
├── project.yml                 XcodeGen spec → generates DogWalkMap.xcodeproj
├── DogWalkMap/
│   ├── DogWalkMapApp.swift     app entry, SwiftData container
│   ├── Models.swift            Walk, WalkPoint, PlaceNote, DogContact (+ ContactCategory)
│   ├── WalkRecorder.swift      CLLocationManager wrapper that records walks
│   ├── ClaudeClient.swift      Messages API client
│   ├── AppState.swift          shared UI state + Settings (UserDefaults/Keychain)
│   ├── Keychain.swift, GeoUtils.swift
│   ├── Views/                  Map, Walks, Notes, Contacts, ContactEdit, AskClaude, Settings
│   ├── Assets.xcassets         app icon (1024 px) + accent color
│   └── PrivacyInfo.xcprivacy   privacy manifest (required by App Store)
└── DogWalkMapTests/            XCTest: GeoUtils, ClaudeClient (stubbed network), SwiftData models
```

## 1. What you need

- **A Mac** running a recent macOS with **Xcode 16 or newer** from the Mac App Store. Apple only allows iOS apps to be built and signed on macOS, so this part can't be done on your Ubuntu machine. If you don't have a Mac, a cloud Mac (MacStadium, AWS EC2 Mac, or Codemagic/Bitrise CI) works.
- **XcodeGen**, which turns `project.yml` into an Xcode project: `brew install xcodegen`. It needs [Homebrew](https://brew.sh).
- **No map key.** Apple MapKit is free and needs no key.

## 2. Generate and open the project

```bash
cd DogWalkMap/ios
xcodegen generate          # creates DogWalkMap.xcodeproj (re-run after adding/removing files)
open DogWalkMap.xcodeproj
```

In Xcode, select the **DogWalkMap** target, open **Signing & Capabilities**, and pick your **Team**. A free Apple ID works for running on your own phone. Change the bundle identifier if `com.dogwalkmap.app` is taken. The *Background Modes → Location updates* capability is already set by `project.yml`.

## 3. Run

- **Simulator.** Pick an iPhone 16 simulator and press ⌘R. To fake a walk, use **Features → Location → City Run** or **Freeway Drive** in the Simulator menu.
- **Your iPhone.** Plug it in, or pair it over Wi-Fi, and select it. On the phone, enable **Settings → Privacy & Security → Developer Mode**. With a free Apple ID, also trust the developer under **Settings → General → VPN & Device Management**.

## 4. Test

Press ⌘U in Xcode, or run from the command line:

```bash
xcodebuild test -project DogWalkMap.xcodeproj -scheme DogWalkMap \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

The unit tests stub the network, so they never call the real Claude API. The manual checklist is the same as Android's. Pay extra attention to recording with the phone locked: the blue location pill should show, and the route should continue.

## 5. Archive and submit to the App Store

1. **Apple Developer Program.** Enroll at [developer.apple.com/programs](https://developer.apple.com/programs/) ($99/year). Then set your Team ID as `DEVELOPMENT_TEAM` in `project.yml`, or choose it in Xcode.
2. **App Store Connect.** At [appstoreconnect.apple.com](https://appstoreconnect.apple.com), go to *Apps → + → New App*. Choose iOS, pick the bundle ID (Xcode registers it automatically on the first signed build), and enter a name and SKU.
3. **Version.** Set `MARKETING_VERSION` (for example 1.0.0) and bump `CURRENT_PROJECT_VERSION` for every upload. Both live in `project.yml`, so re-run `xcodegen generate` after changing them.
4. **Archive.** In Xcode, choose **Any iOS Device (arm64)** as the destination, then **Product → Archive**. In the Organizer that opens, choose **Distribute App → App Store Connect → Upload**.
5. **TestFlight.** The build appears after processing, in about 5–30 minutes. Add yourself and others as internal testers and try it on real devices.
6. **Fill in the App Store listing:**
   - **Screenshots.** At least the 6.9" iPhone size (1320×2868, or 1290×2796). Take them from the iPhone 16 Pro Max simulator with ⌘S.
   - **Description, keywords, support URL, privacy policy URL** (see `../docs/PRIVACY_POLICY_TEMPLATE.md`).
   - **App Privacy** ("nutrition label"). Declare *Location → Coarse Location* (sent with Ask Claude questions; not linked to identity; not used for tracking) and *User Content → Other User Content* (the questions; same answers). Precise GPS for walks stays on the device, so it isn't "collected". This matches `PrivacyInfo.xcprivacy`.
   - **Age rating** questionnaire.
   - **Export compliance.** Already answered by `ITSAppUsesNonExemptEncryption = NO`, because the app uses only standard HTTPS.
7. **App Review notes.** These matter for this app:
   - *Background location:* "Location is used in the background only while the user is actively recording a dog walk they started. Recording stops when they tap Finish walk. The app requests When-In-Use permission only."
   - *Claude feature:* reviewers need to try it. Either give a limited, spend-capped test API key in the notes ("paste into Ask Claude → Settings") or explain that the feature is optional and requires the user's own Anthropic key. Supplying a key avoids rejection under guideline 2.1 (incomplete features).
   - *Third-party AI disclosure:* the app shows a consent prompt before the first question is sent to Anthropic, which guideline 5.1.2(i) requires.
8. **Submit for Review.** Reviews typically take 1–3 days.
