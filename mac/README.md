# OpenBuds for Mac

A native macOS version of [OpenBuds](../README.md): noise control, EQ presets, touch controls and battery for **realme Buds Air 5**. No account, no ads, no tracking. The app is sandboxed without a network entitlement, so macOS itself blocks it from the internet.

It has the Android app's features, colours, fonts and shapes in a laptop layout: a sidebar, two-column pages, pop-up menus and a menu bar with shortcuts.

## Install

Needs macOS 15 or newer, on Apple silicon or Intel.

1. Download `OpenBuds-1.0.0.dmg` from the [Mac release](https://github.com/linux-pilot/openBuds/releases/tag/mac-v1.0.0), open it, and drag OpenBuds to Applications.
2. Open OpenBuds. The app is not notarized by Apple, so macOS blocks it the first time: go to System Settings → Privacy & Security, scroll down, and click *Open Anyway*.

## Use

1. Pair the earbuds in System Settings → Bluetooth.
2. Close realme Link and OpenBuds on your phone: the earbuds accept only one control connection.
3. Open OpenBuds, allow Bluetooth, and click your earbuds.

## Build

Needs Xcode.

```bash
scripts/build-app.sh
open build/OpenBuds.app
```

`scripts/make-dmg.sh` builds the app and packs it into `build/OpenBuds-<version>.dmg`.

The app is signed ad hoc, so macOS asks for Bluetooth again after every rebuild.

## Shortcuts

| Keys | Action |
|---|---|
| ⌘1 – ⌘4 | Home, Sound, Touch, More |
| ⇧⌘G | Game mode |
| ⇧⌘D | Disconnect |

Noise control and EQ presets are also in the *Controls* menu. Closing the window quits the app and frees the earbuds.

## Code layout

| Path | What |
|---|---|
| `Sources/OpenBuds/Protocol/` | Packet framing, command IDs, payload builders and parsers |
| `Sources/OpenBuds/Bluetooth/` | RFCOMM link (IOBluetooth), Bluetooth permission, paired devices |
| `Sources/OpenBuds/BudsModel.swift` | Handshake, state, event handling |
| `Sources/OpenBuds/UI/` | Theme, icons, drawings, onboarding, window and pages |

## Test and debug

`swift test` runs the protocol tests. `SNAPSHOT_DIR=/some/folder swift test --filter ScreenSnapshots` also renders every screen with sample data.

Watch every packet:

```bash
log stream --level debug --predicate 'subsystem == "app.openbuds.mac"'
```

Builds made with `scripts/build-app.sh debug` also send any raw command posted as a distributed notification named `app.openbuds.DEBUG_SEND`, whose object is the command and data in hex, such as `01 06`.

## License

GPL-3.0-or-later, like the original. Bricolage Grotesque and Figtree are under the SIL Open Font License 1.1 (see `licenses/`). Not affiliated with realme or OPPO.
