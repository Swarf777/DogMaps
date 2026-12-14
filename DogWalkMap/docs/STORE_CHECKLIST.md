# Store submission checklist

## Accounts and money
| | Google Play | Apple App Store |
|---|---|---|
| Account | Play Console, $25 one-time, ID verification | Apple Developer Program, $99/year |
| Extra gate | New personal accounts: closed test, 12+ testers, 14 days | None, but TestFlight is strongly recommended |
| Build to upload | `app-release.aab` (`./gradlew bundleRelease`) | Xcode Archive → Upload |
| Review time | Hours to a few days | Typically 1–3 days |

## Shared assets
- [ ] Final app name and a unique app ID or bundle ID (replace `com.dogwalkmap.app`)
- [ ] **Privacy policy URL.** Fill in `PRIVACY_POLICY_TEMPLATE.md` and host it. GitHub Pages or Google Sites is fine.
- [ ] Support URL or email
- [ ] Short description (Play: 80 characters) and a full description
- [ ] Icon. The Android 512 px icon is in `android/store/icon-512.png`, and the iOS 1024 px icon is in the asset catalog. Replace both with your own art if you like.
- [ ] Screenshots of the map (street and satellite), a walk in progress, contacts, and Ask Claude
  - Play: 2–8 phone screenshots, plus a 1024×500 feature graphic
  - Apple: 6.9" iPhone screenshots (1320×2868 or 1290×2796)
- [ ] A spend-capped Anthropic test API key for reviewers, given in the review notes. Create a separate key in the Console with a low monthly limit, and revoke it after approval.

## Privacy answers (consistent across both stores)
| Data | Where it goes | Play "Data safety" | Apple "App Privacy" |
|---|---|---|---|
| Precise GPS (walk routes, map) | Stays on device | Location: collected = No (processed on device only)* | Not collected |
| Map-center coordinates + area name | Sent to Anthropic with an Ask Claude question | Approximate location: shared with a service provider for app functionality | Coarse Location: not linked to the user, no tracking |
| Questions typed into Ask Claude | Sent to Anthropic | Other user-generated content: shared for app functionality | Other User Content: not linked, no tracking |
| Walks, notes, contacts | On device only | Not collected | Not collected |
| Claude API key | Device keystore or keychain only | Not collected | Not collected |

\* Google treats data that is processed only on the device as not "collected". Google Maps SDK may itself receive location to render tiles. See Google's SDK data-disclosure page for Maps SDK for Android and include what it lists.

## Location-specific review items
- **Android:** the Play Console *Foreground service* declaration for `FOREGROUND_SERVICE_LOCATION`, with a short video. The app does not request `ACCESS_BACKGROUND_LOCATION`.
- **iOS:** the `UIBackgroundModes: location` justification goes in the review notes. The app only asks for When-In-Use permission.

## AI-feature items
- Both apps ask for consent before the first request to Anthropic, and the consent text names Anthropic and what is sent.
- The answers carry a "may be wrong, confirm with the business or a vet" note.
- Apple 5.1.2(i): disclose third-party AI sharing. This is covered by the consent prompt and the privacy policy.
- Content rating: answer "user-generated content / AI-generated content" truthfully in both questionnaires.
