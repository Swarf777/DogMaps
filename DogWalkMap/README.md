# DogWalk Map

A local-first mobile app for dog owners. You can:

- **Map walks.** Record your route with GPS. It shows as a line on the map, with distance and time, and you can name each walk and add notes.
- **Pin place notes.** Drop a private note on any spot: a water fountain, a muddy stretch of trail, an off-leash meadow.
- **Keep dog contacts.** Store vets, emergency vets, groomers, boarding kennels, sitters, walkers, daycares, trainers, pet stores and dog parks. Each one gets your own notes, a 1–5 rating and an optional map pin. You can call, get directions or open the website with one tap.
- **Switch map views.** The home screen offers street, satellite and hybrid maps.
- **Ask Claude.** This optional screen lets you ask dog-focused questions about the area you are looking at, such as off-leash parks, trails that allow dogs, emergency vets or seasonal hazards. You can turn on web search for current information and save an answer as a place note.

Everything you record (walks, notes, contacts) stays in a database on the phone. There is no server and no account. Only the Ask Claude screen uses the internet besides map tiles. It sends three things to Anthropic, using the user's own API key, and only after the user agrees once: the question, the area name and the map-center coordinates.

```
DogWalkMap/
├── android/     Kotlin · Jetpack Compose · Google Maps (maps-compose) · Room · OkHttp
│   └── README.md    build, test and Google Play submission steps
├── ios/         Swift · SwiftUI · Apple MapKit · SwiftData · XcodeGen
│   └── README.md    build, test and App Store submission steps
└── docs/
    ├── STORE_CHECKLIST.md        everything both stores will ask you for
    └── PRIVACY_POLICY_TEMPLATE.md  fill in and host it (both stores require a URL)
```

## Map APIs

| | Android | iOS |
|---|---|---|
| SDK | Google Maps SDK for Android, via `maps-compose` | Apple MapKit for SwiftUI |
| Street / satellite / hybrid | `MapType.NORMAL / SATELLITE / HYBRID` | `.standard / .imagery / .hybrid` |
| Key needed | Yes. You need a Google Maps Platform key, and mobile map loads are free of charge. | No. MapKit is free and needs no key. |

## Claude integration

Both apps call the [Messages API](https://docs.claude.com/en/api/messages) directly: `POST https://api.anthropic.com/v1/messages` with the headers `x-api-key` and `anthropic-version: 2023-06-01`.

- **Key.** The user pastes a key from the [Claude Console](https://console.anthropic.com/settings/keys) into Settings. Android encrypts it with the Keystore, and iOS keeps it in the Keychain. It is never backed up or sent anywhere else, and usage is billed to the user's own Anthropic account.
- **Model.** The default is `claude-sonnet-5-5`, and you can change it in Settings.
- **Prompt.** A dog-focused system prompt carries the area label and coordinates.
- **Web search.** An optional toggle adds the server-side `web_search_20250305` tool, and the answer then shows its sources. Searches cost extra, and an org admin may have to enable web search in the Console.

**If you'd rather pay for usage yourself** and not ask users for a key, put a small proxy between the app and Anthropic. A Cloudflare Worker or Cloud Run service works. It holds your key, adds rate limiting and per-device auth, and forwards to `/v1/messages`. You then change `baseUrl`/`baseURL` in `ClaudeClient` and remove the key field. **Never ship your own API key inside the app binary**, because it can be extracted.

## Where to start

1. Android, on your Ubuntu machine: read [`android/README.md`](android/README.md).
2. iOS: this needs a Mac with Xcode, because Apple doesn't allow iOS builds on Linux. Read [`ios/README.md`](ios/README.md).
3. Before submitting to either store, work through [`docs/STORE_CHECKLIST.md`](docs/STORE_CHECKLIST.md).

## Change before publishing

- The app ID `com.dogwalkmap.app`. Change it in `android/app/build.gradle.kts` (`applicationId`) and `ios/project.yml` (`PRODUCT_BUNDLE_IDENTIFIER`) to a reverse domain you control, such as `com.fancler.dogwalkmap`.
- The app name "DogWalk Map". Search the stores first to make sure the name is free.
- The map's starting location is Missoula, MT, and it is used only until GPS gets a fix. The setting is in `MapScreen.kt` and `MapScreen.swift`.
