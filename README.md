# OpenBuds

An open-source Android app for **realme Buds Air 5**: noise control, EQ presets, touch controls and battery, with no account, no ads, no tracking and no internet permission.

It talks to the earbuds directly over Bluetooth (RFCOMM/SPP) using the protocol documented in [docs/protocol.md](docs/protocol.md). Other realme buds that use the same "TL" protocol (listed in that document's Appendix B) will probably work too, but are untested.

> **Status: early, working.** Tested on a real Buds Air 5: connecting, battery, all noise-control modes, EQ presets, toggles and touch-control writes work. Noise control can only be changed while the buds are in your ears.

## Features

- Noise control: Off / Noise cancellation (Smart, Max, Moderate, Mild) / Transparency
- EQ presets: Nature Balance, Bass Boost, Clear Vocals, Clear Bass
- Toggles: game mode, enhance voices, smart de-wind, dynamic bass, auto play/pause, auto answer, dual-device connection
- Touch controls: double tap, triple tap and press-and-hold for each earbud
- Battery for left, right and case, live-updated

## Install

Download `OpenBuds-1.0.0.apk` from the [latest release](https://github.com/linux-pilot/openBuds/releases/latest) and open it on your phone (allow installing from your browser or file manager when Android asks). Android 8.0 or newer.

There is also a [native Mac app](mac/README.md): download `OpenBuds-1.0.0.dmg` from the [Mac release](https://github.com/linux-pilot/openBuds/releases/tag/mac-v1.0.0). macOS 15 or newer.

## Build

Requires JDK 17+ and the Android SDK (platform 37).

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

Signed release builds read their key from a `keystore.properties` file in the project root (git-ignored; the format is in `app/build.gradle.kts`). Without it, `./gradlew assembleRelease` produces an unsigned APK.

## Use

1. Pair the earbuds in Android's Bluetooth settings.
2. **Close or force-stop realme Link**: the earbuds accept only one control connection.
3. Open OpenBuds, allow *Nearby devices*, and tap your earbuds.

## Code layout

| Path | What |
|---|---|
| `mac/` | The Mac app, a separate Swift package with its own README |
| `protocol/Framing.kt` | Packet and link-frame encoding, stream reassembly (pure Kotlin, unit-tested) |
| `protocol/Commands.kt` | Command IDs, enums, payload builders and parsers |
| `bt/BudsConnection.kt` | RFCOMM socket, 50 ms write pacing, request/reply matching, auto-reply to the time request |
| `ui/BudsViewModel.kt` | Handshake, state, event handling |
| `ui/BudsScreen.kt` | Top-level screen: picker, connecting, and the four tabs with the navigation bar |
| `ui/OnboardingScreens.kt`, `ui/ControlTabs.kt` | Welcome, device picker, connecting; Home, Sound, Touch and More tabs |
| `ui/theme/`, `ui/components/` | Material 3 Expressive theme (colours, type, motion), icons and shared pieces |

## Debugging

`adb logcat -s BudsConnection` shows every packet sent (`->`) and received (`<-`). Debug builds can also send any raw command: `adb shell am broadcast -a app.openbuds.DEBUG_SEND -p app.openbuds --es cmd 0109 --es data ""` (the reply is logged under `BudsViewModel`). To compare with the official app, enable *Bluetooth HCI snoop log* in Developer options, use realme Link, then open the log in Wireshark (see docs/protocol.md §11).

## Legal

This project is independent and not affiliated with realme or OPPO. It was written from a protocol description, contains no code or assets from the official app, and exists for interoperability with hardware you own.

## License

GPL-3.0-or-later. The bundled fonts, [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) and [Figtree](https://github.com/erikdkennedy/figtree), are under the SIL Open Font License 1.1 (see `licenses/`).
