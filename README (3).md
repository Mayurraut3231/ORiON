<div align="center">

# ORiON

**A music app that follows your mood.**
Built with Kotlin Multiplatform and Compose, for Android and desktop.

[![Release](https://img.shields.io/github/v/release/Mayurraut3231/ORiON?style=flat-square)](https://github.com/Mayurraut3231/ORiON/releases/latest)
![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin_Multiplatform-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.12.2-4285F4?style=flat-square)
![Android](https://img.shields.io/badge/Android-API_26%E2%80%9337-3DDC84?style=flat-square&logo=android&logoColor=white)

[Download](#download) · [Features](#features) · [Architecture](#architecture) · [Tech stack](#tech-stack) · [Build from source](#build-from-source)

</div>

---

## About

ORiON is a music player where you start from how you feel. Pick a mood such as Relax, Workout or Romance, and the home screen reshapes itself around mixes, replays and similar artists. One shared Kotlin codebase powers the Android app and the desktop app.

Created and maintained by **Mayur Raut**.

## Download

| Platform | Status | Link |
| --- | --- | --- |
| Android (API 26+) | Available | [Latest APK](https://github.com/Mayurraut3231/ORiON/releases/download/v1.1.1/androidApp-universal-release.apk) |
| Windows | Coming later | Not released yet |
| macOS / Linux | Planned (desktop JVM target) | Not released yet |
| iOS | Planned (native framework target) | Not released yet |

All builds are listed on the [Releases page](https://github.com/Mayurraut3231/ORiON/releases).

## Features

- **Mood-based home.** Filter by All, Mood, Relax, Sleep, Energize, Sad, Romance, Feel Good, Workout, Party, Commute and Focus.
- **Song mixes and Listen again.** Pick up where you left off, with replay mixes and recommendations.
- **Now playing.** Synced lyrics, stream quality details and a full-screen player.
- **Radio and Mix.** Start from a search or an artist and keep playing.
- **Library.** Favorites, Downloaded and Most Played, with offline downloads.
- **Analytics.** See what you listen to most.
- **Dynamic themes.** Colors follow the artwork, with light and dark looks.
- **Audio pipeline.** FFmpeg-based decoding with an automatic equalizer (AutoEQ) and spatial output.
- **Everywhere you listen.** Casting, Android Auto and desktop media controls, plus home screen widgets.

## Architecture

ORiON is a layered, multiplatform app. Each layer depends only on the layer below it, and platform code stays at the edges.

```mermaid
flowchart TD
    A["Client targets<br/>Android · Desktop JVM · iOS · Shared KMP code"]
    B["Presentation layer<br/>Compose Multiplatform · Material 3 Expressive · Dynamic theme · Haze · Navigation"]
    C["Interaction flow<br/>User intent → ViewModel → StateFlow → UI state"]
    D["Domain layer<br/>Modules · Use cases · Contracts"]
    E["Data layer<br/>Local storage · Caching · Serialization"]
    F["Media extraction & integration"]
    G["Media engine<br/>Media3 + FFmpegKit"]
    H["Device capability"]
    I["Security & integrity"]
    J["Platform abstraction"]
    K["Infrastructure & runtime<br/>Networking · Concurrency · UI runtime · Observability · Build"]

    A --> B --> C --> D --> E
    E --> F
    E --> G
    F <--> G
    F --> H
    G --> J
    H <--> I <--> J
    H --> K
    I --> K
    J --> K
```

### Client targets

| Target | Details |
| --- | --- |
| Android | API 26–37. Compose, Glance widgets, Android Auto |
| Desktop (JVM) | Windows, macOS and Linux. Compose Desktop, system tray |
| iOS | Native framework with Swift interop and a UI bridge |
| Unified experience | Shared codebase with Kotlin Multiplatform 2.4.21 |

### Presentation layer

Declarative, reactive UI built with Compose Multiplatform 1.12.2.

- **Material 3 Expressive** (1.5.0-alpha22) for components.
- **Dynamic theme** from artwork with MaterialKolor and KMPalette.
- **UI effects** with Haze and LiquidGlass.
- **Navigation** 2.9.2.

### Interaction flow (MVI / MVVM)

```
User intent  →  ViewModel  →  StateFlow  →  UI state
```

The UI sends intents to a ViewModel. The ViewModel updates a `StateFlow`, and the UI renders the latest state. This keeps screens predictable and easy to test.

### Domain layer

Business logic and use cases, independent of any platform.

- **Modules:** Playback, Library, Discovery, User, Sync.
- **Use cases:** for example `PlayMedia()`, `FetchRecommendations()` and `ManagePlaylist()`.
- **Contracts:** repository interfaces and models.

### Data layer

Persistence, caching and data management.

- **Local storage:** Room 2.8.5, DataStore 1.3.0, Okio 3.18.2.
- **Caching strategy:** memory, disk and metadata caches.
- **Serialization:** Kotlinx Serialization 2.4.21 and Gson 2.14.0.

### Media extraction and integration layer

Provider adapters bring content and metadata into the app.

- **Providers:** YouTube Music (InnerTube and QuickJS), NewPipe, Spotify API, Last.fm, Discord RPC.
- **Parsing and processing:** Ksoup, Kuromoji, Pinyin4j.

### Media engine

Playback and audio pipeline on Media3 1.11.1 with FFmpegKit 6.0.1.

```
Source resolve  →  Decode  →  DSP (AutoEQ)  →  Output (Spatial)
```

Casting, Android Auto and desktop controls sit on top of the engine.

### Device capability layer

WorkManager 2.12.0 for background work, CameraX 1.6.2 and ZXing 3.5.4 for QR scanning, and Glance widgets.

### Security and integrity layer

R8 and ProGuard, SecurityGuard, anti-tamper checks, certificate validation, root detection and Sentry 6.61.1.

### Platform abstraction layer

Kotlin `expect/actual` declarations, platform APIs, system services and Glance widgets keep platform details out of shared code.

### Cross-cutting concerns

Koin 4.2.2 for dependency injection, Coroutines 1.11.0, logging, error handling, analytics and feature flags.

### Infrastructure and runtime

| Area | Tools |
| --- | --- |
| Networking | Ktor 3.6.0, OkHttp 5.5.1, HTTP/2, WebSockets, Brotli |
| Concurrency | Kotlin Coroutines, AtomicFU, structured concurrency |
| UI runtime | Compose Runtime, Skia, multiplatform rendering |
| Observability | Sentry, CustomActivityOnCrash, performance metrics |
| Build tooling | Gradle 9.8.1, version catalog, Toolchain (Foojay) |

## Tech stack

| Category | Technology |
| --- | --- |
| Language | Kotlin (Multiplatform 2.4.21) |
| UI | Compose Multiplatform 1.12.2, Material 3 Expressive 1.5.0-alpha22 |
| Architecture | MVI / MVVM, StateFlow |
| DI | Koin 4.2.2 |
| Async | Coroutines 1.11.0 |
| Storage | Room 2.8.5, DataStore 1.3.0, Okio 3.18.2 |
| Networking | Ktor 3.6.0, OkHttp 5.5.1 |
| Media | Media3 1.11.1, FFmpegKit 6.0.1 |
| Background work | WorkManager 2.12.0 |
| Crash and monitoring | Sentry 6.61.1 |
| Build | Gradle 9.8.1 with version catalog |

## Build from source

**Requirements**

- JDK 17 or newer (the Gradle toolchain resolves it through Foojay).
- Android Studio or IntelliJ IDEA with the Kotlin Multiplatform plugin.
- Android SDK for API 26–37 to build the Android app.

**Steps**

```bash
git clone https://github.com/Mayurraut3231/ORiON.git
cd ORiON

# Android release APK (module name as used by the published APK)
./gradlew :androidApp:assembleRelease

# Desktop (JVM) app: use the run task of your desktop module
./gradlew :desktopApp:run
```

> Module and task names may differ in your checkout. Run `./gradlew projects` and `./gradlew tasks` to list them.

## Project structure

The exact folders may vary, but the code follows the layers above.

```
ORiON/
├── androidApp/       Android entry point
├── desktopApp/       Desktop (JVM) entry point
├── shared/           Kotlin Multiplatform code
│   ├── presentation/ Compose UI, navigation, theme
│   ├── domain/       Modules, use cases, contracts
│   ├── data/         Storage, caching, serialization
│   ├── media/        Provider adapters and playback engine
│   └── platform/     expect/actual declarations
└── gradle/           Version catalog and wrapper
```

## Roadmap

- [x] Android app
- [ ] Windows release
- [ ] macOS and Linux builds
- [ ] iOS app

## Notes

ORiON is an independent project. It is not affiliated with or endorsed by YouTube, Spotify, Last.fm or Discord. Their names and trademarks belong to their owners. Please follow the terms of any service you connect.

## Contributing

Issues and pull requests are welcome. Please open an issue to discuss larger changes first.

## License

Add a `LICENSE` file to this repository and name the license here.

---

<div align="center">

Made by [Mayur Raut](https://github.com/Mayurraut3231)

</div>
