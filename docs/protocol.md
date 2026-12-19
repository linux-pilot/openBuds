# realme Buds Air 5: Control Protocol Specification

*An open-source reference for building your own app (Android, Linux, desktop) that controls realme Buds Air 5 without the official **realme Link** app.*

| | |
|---|---|
| Source analysed | `realme Link.apk`, package `com.realme.link`, version **5.8.811.2814** (versionCode 530214), SHA-256 `88325841d6d189c614acf65c96a447c2dbe9b3314667efbc7446869768e431e7` |
| Method | Static decompilation (JADX) of the Kotlin/Java code and bundled assets. The APK was **never executed**, and **no traffic from real earbuds was captured.** |
| Target device | **realme Buds Air 5**: model ID `062012`, uses the app's **"TL" protocol stack** |
| Status | Everything below is read from the app's code. Byte layouts are exact as the app builds them, but nothing here was tested on hardware. Items marked ⚠️ are inferred or unverified. |

---

## Table of contents

1. [TL;DR](#1-tldr)
2. [How the app picks a protocol per model](#2-how-the-app-picks-a-protocol-per-model)
3. [Transport: Bluetooth Classic SPP](#3-transport-bluetooth-classic-spp)
4. [Framing](#4-framing)
5. [Connection / startup sequence](#5-connection--startup-sequence)
6. [Command reference](#6-command-reference)
7. [Feature recipes for Buds Air 5](#7-feature-recipes-for-buds-air-5)
8. [Unsolicited messages from the earbuds](#8-unsolicited-messages-from-the-earbuds)
9. [Reference implementation (Python)](#9-reference-implementation-python)
10. [Building your app](#10-building-your-app)
11. [Unknowns and how to verify](#11-unknowns-and-how-to-verify)
12. [Appendix A: Buds Air 5 feature config (bundled JSON)](#appendix-a-buds-air-5-feature-config)
13. [Appendix B: Other realme models using the same stack](#appendix-b-other-models-using-the-tl-stack)
14. [Appendix C: Where things live in the APK](#appendix-c-where-things-live-in-the-apk)

---

## 1. TL;DR

- Connect over **Bluetooth Classic RFCOMM** to the standard **SPP UUID `00001101-0000-1000-8000-00805F9B34FB`**. The phone must already be paired with the buds (normal Bluetooth pairing). No login, no cloud, and no encryption or authentication on this link.
- Every message is a **5-byte header + payload** (*packet*), wrapped in a **link frame** that starts with `0xAA`:

  ```
  AA <len varint> 00 00 | <cmd u16 LE> <tid u8> <dlen u16 LE> <data...>
  ```
- A response uses the same command ID with bit 15 set (`cmd | 0x8000`), and its first data byte is a **status** (`0` = OK).
- Key commands for the Air 5:

| What | Send (cmd, data) |
|---|---|
| ANC **on (Max)** | `0x0404`, `01 01 08` |
| ANC **off** | `0x0404`, `01 01 01` |
| **Transparency** | `0x0404`, `01 01 02` |
| ANC strength Mild / Moderate / Max / Smart | `0x0404`, `01 01 04` / `10` / `08` / `20` |
| EQ preset (Balanced / Bass Boost / Clear Vocals / Clear Bass) | `0x0406`, `00` / `01` / `02` / `03` |
| Game mode on/off | `0x0403`, `06 01` / `06 00` |
| Gesture: e.g. left double-tap = next track | `0x0401`, `01  01 01 02 06` |
| Battery | `0x0106` (no data) → `[status][n][(who, level\|charging<<7)…]` |

The full framing worked example: set ANC to Max with transfer-ID 5:

```
AA 0A 00 00 04 04 05 03 00 01 01 08
```

---

## 2. How the app picks a protocol per model

realme sells earbuds built on different chip/firmware vendors, and the app has **three different protocol stacks** plus an Airoha SDK:

| `sdkVendor` | Java implementation | Notes |
|---|---|---|
| `VENDOR_TL` | `com.realme.iot.headset.tl.TLHeadsetConnectionImp` | **Used by Buds Air 5** and every model bundled in the APK |
| `VENDOR_WM` | `com.realme.iot.headset.wm.WMHeadsetManagerImpl` | older models |
| `VENDOR_LD` | `com.realme.iot.headset.ld.LDHeadsetManagerImpl` | older models |

The choice is made per **Bluetooth device name**, using a "RUS" config. The app fetches it from realme's server, and a copy for each model ships in `assets/headsetRusConfig/`. The asset filenames are obfuscated device names: `name = xor(b64decode(xor(b64decode(filename))))` with key `"#*8&@45***453$"` and the per-byte `^ (i & 0xFF)` (`ConstantEncrypt.a`). Decoding gives, for example:

| Device name (BT name) | modelId | vendor | SPP UUID type |
|---|---|---|---|
| **realme Buds Air 5** | **062012** | **VENDOR_TL** | **TYPE_DEFAULT** |
| realme Buds Air 5 Pro | 061C12 | VENDOR_TL | TYPE_DEFAULT |

(See [Appendix B](#appendix-b-other-models-using-the-tl-stack) for all 34.) For the Air 5, `productAttr` also sets `noiseControlProtocol = PROTOCOL_STANDARD` and `pullSwitchProtocol = PROTOCOL_STANDARD`, which select some command variants noted below.

The config also tells the UI **which features to show** for the model (`viewItems`). For the Air 5 that is: ANC modes (on / off / transparency), ANC strength (Smart / Max / Moderate / Mild), Enhance voices, wind-noise reduction, EQ presets + custom EQ, Dynamic bass, Volume enhancer (India region only), Dolby Atmos (phone-side), Game mode, Earbud fit test, gestures, Auto play/pause, Auto answer, Camera, Find earbuds, Find phone, Themes, and usage time. The full JSON is in [Appendix A](#appendix-a-buds-air-5-feature-config).

---

## 3. Transport: Bluetooth Classic SPP

| Item | Value | Source |
|---|---|---|
| Link | Bluetooth BR/EDR **RFCOMM** (client) | `BRClientConnection.createSocket()` uses `BluetoothDevice.createRfcommSocketToServiceRecord(uuid)` |
| UUID (`TYPE_DEFAULT`, **Air 5**) | `00001101-0000-1000-8000-00805F9B34FB` (standard Serial Port Profile) | `BaseBRDevice.K` = `LDConstant.b` |
| UUID (`TYPE_SELF_PROTOCOL`, some other models) | `0000079A-D102-11E1-9B23-00025B00A5A5` | `BaseBRDevice.L` |
| Max frame size | 512 bytes by default (`OPPOv1Wrapper` max frame size = MTU, default 512) | `DeviceConnectionImpl` |
| Inter-frame delay | **50 ms** between written frames (the config's `sppCmdInterval` overrides it; the Air 5 config leaves it unset) | `DeviceConnectionImpl` / `TLVDataProcesser.m()` |
| Security | None at the protocol level; relies on Bluetooth pairing | n/a |

Practical notes:

- **Android:** `device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"))`, then `connect()`. Requires `BLUETOOTH_CONNECT` (API 31+). Cancel discovery first.
- **Linux:** a plain `socket(AF_BLUETOOTH, SOCK_STREAM, BTPROTO_RFCOMM)`. Find the RFCOMM channel with `sdptool browse <MAC>` (look for "Serial Port") or by SDP lookup, then connect.
- **Windows:** the paired buds expose a virtual COM port for SPP, or use `BluetoothSocket` in 32feet.NET or WinRT `RfcommDeviceService`.
- The audio profiles (A2DP/HFP) keep working; SPP is a separate RFCOMM channel used only for control.

---

## 4. Framing

Two layers: an inner **packet** carried inside one or more outer **link frames** (the app's `OPPOv1Wrapper`).

### 4.1 Packet (inner layer), `tl/protocol/packet/Packet.java`

```
offset  size  field
0       2     command id      uint16 little-endian; bit15 (0x8000) = this is a response
2       1     transfer id     uint8, per-device counter 0..255 then wraps to 0
3       2     data length     uint16 little-endian
5       N     data
```

- **Requests** from the app use a fresh transfer ID (`PacketFactory.f()`: per-MAC counter that starts at 0 and wraps after 255).
- **Responses** echo the request's command ID **OR `0x8000`** and the **same transfer ID**. Match replies on `(cmd & 0x7FFF, tid)`.
- A response's `data[0]` is a **status byte**: `0` = success; anything else is an error code (`CommandUtil.n`).
- When the **earbuds** start an exchange (groups `0x02xx` notify, `0x05xx` request), the app answers with `cmd | 0x8000` and the same `tid` (`Packet.c()`).

Command ID groups (high byte, `cmd & 0x7F00`), as dispatched in `TLHeadsetConnectionImp.r5()`:

| Group | Meaning | Handler class |
|---|---|---|
| `0x01xx` | **Get / query** | `PollCommandManager` |
| `0x02xx` | **Notifications** (subscribe + events) | `NotificationCommandManager` |
| `0x03xx` | Firmware upgrade (OTA) | `UpgradeManager` ⚠️ *don't implement unless you know what you're doing* |
| `0x04xx` | **Set** | `SetCommandManager` |
| `0x05xx` | **Requests from the earbuds** to the phone | `RequestCommandManager` |
| `0x0Fxx` | Debug / log collection | `DebugCommandManager` |

### 4.2 Link frame (outer layer), `tl/internal/message/wrapper/OPPOv1Wrapper.java`

```
offset  size     field
0       1        SOF = 0xAA
1       1..2     LEN  (LEB128 varint: 7 bits per byte, low bits first, bit7 = "more")
1+L     1        CTRL: bits0-1 = fragment type, bit2/bit3 = flags (always 0 for normal commands)
2+L     1        0x00 (reserved)
3+L     0/1      FSN, the fragment sequence number (present ONLY when fragment type != 0)
...     ...      payload = a slice of the packet bytes
```

- `L` = number of bytes in the LEN varint (1 if `LEN <= 127`).
- **LEN counts everything after the LEN field**: `LEN = 2 + payload` for a single frame, or `3 + payload` for a fragment that carries an FSN.
- **Fragment type** (CTRL & 3): `0` = single complete frame (no FSN byte), `1` = first, `2` = middle, `3` = last. FSN = 0, 1, 2, … for each fragment.
- **No checksum / CRC** is used on this link.
- Fragmentation only happens if a packet exceeds the max frame size (≈ 512 bytes). Normal commands are tiny, so you will almost always send **single frames**:

```
AA  <varint(len(packet)+2)>  00  00  <packet>
```

- **Receiving:** the stream can deliver partial frames or several frames at once. Buffer the bytes, find `0xAA`, decode the varint, and wait until `1 + L + LEN` bytes are available. For fragmented messages, concatenate the payloads of types 1, 2, … until type 3 arrives, then parse the result as one packet (`TLVDataProcesser.h()`).

### 4.3 Worked example

Set ANC to "Max" (`cmd 0x0404`, data `01 01 08`), transfer ID `0x05`:

```
packet = 04 04 | 05 | 03 00 | 01 01 08                 (8 bytes)
frame  = AA | 0A | 00 | 00 | 04 04 05 03 00 01 01 08    (LEN = 8 + 2 = 0x0A)
```

Expected reply (success):

```
AA 08 00 00 | 04 84 | 05 | 01 00 | 00
              ^cmd 0x8404 ^tid  ^dlen   ^status OK
```

---

## 5. Connection / startup sequence

What the official app does after the RFCOMM socket connects (`TLHeadsetConnectionImp` → `PollCommandManager.t0()` → `l0()` → `i()`):

1. **50 ms after connecting**, send **`0x0100` Get supported commands** (no data).
2. The reply's data is `[status][bitmap…]`. Bit *j* of bitmap byte *k* (LSB first) means **capability index `8k + j`** is supported. Each index unlocks a set of command IDs (`Protocol.b2`, see [§6.6](#66-capability-bitmap-from-0x0100)). The app **refuses to send** any command not in this set, except `0x0100–0x0104`, `0x010B` and `0x0F00`, which are always allowed. Whether the *firmware* enforces this is unknown. Do the handshake anyway.
3. Then the app queries the initial state, in this order:
   `0x0101` (exchange MTU, data `00 02` = 512) → `0x010B` (color ID) → `0x0106` (battery) → `0x0120` → `0x010D` (switch features) → `0x010C` with `01 01` (ANC mode) and `02 01` (ANC cycle; for `PROTOCOL_STANDARD` models like the Air 5) → `0x0105` (firmware versions) → `0x0107` → `0x0108` (gestures) → `0x0109` (wear status) → `0x010F` (EQ preset) → `0x0110` (volume enhancer) → `0x0111` (auto power-off) → `0x0115` → `0x0122` (all EQ info) → `0x0128` (usage time) → `0x011A` → `0x0118` with `01 01` → `0x0124` (dynamic bass) → `0x012C` → `0x0131` (AI state).
4. **Notifications:** send `0x0200` (get notification capabilities). The reply's data is `[status][count][id…]`. For each ID, subscribe with `0x0201 [id]` (or, if the model supports `0x0205`, subscribe to all at once with `0x0205 [count][id…]`).
5. Send `0x041E [x]` (spatial-audio source: `1` = use phone's spatial audio, `0` = earbud's).
6. **Stay responsive:** answer `0x0500` (time request) and handle `0x0204` events ([§8](#8-unsolicited-messages-from-the-earbuds)).

A minimal app only needs **steps 1, 2, 4 and the time reply**, plus whichever queries feed its UI.

---

## 6. Command reference

Notation: `[x]` = 1 byte, `u16le` = 2-byte little-endian, `u32le` = 4-byte little-endian. All replies start with `[status]`.

### 6.1 Query commands (`0x01xx`, reply = `cmd | 0x8000`)

| Cmd | Request data | Reply data (after `[status]`) | Meaning |
|---|---|---|---|
| `0x0100` | none | bitmap… | Supported capabilities ([§6.6](#66-capability-bitmap-from-0x0100)) |
| `0x0101` | `u16le 512` | `u16le mtu` | Exchange max frame size |
| `0x0102` | `u16le 1946` (`9A 07`) | 2 bytes | ⚠️ unknown handshake (the value 0x079A also appears in the self-protocol UUID) |
| `0x0103` | none | 3 bytes | ⚠️ unknown |
| `0x0104` | ASCII `"001"` (protocol version "0.0.1" with dots removed) | n/a | ⚠️ protocol version exchange |
| `0x0105` | none | `[count]` then ASCII `"a,b,c,a,b,c,…"` (`count` triples) | **Firmware versions**: per triple, the earbud role (1 = left, 2 = right, 3 = case), a type, and the version string |
| `0x0106` | none | `[n]` + n × `[who][lvl]` | **Battery**: who 1 = left, 2 = right, 3 = case; `lvl & 0x7F` = percent, `lvl & 0x80` = charging |
| `0x0107` | none | `[n]` + n × 2 bytes | Upgrade info (OTA) |
| `0x0108` | `[14] 01 03 04 05 06 0B 0C 08 0D 11 1F 1A 1B 00` (list of function IDs the app understands) | `[n]` + n × `[side][button][action][function]` | **Gesture (key) mapping** ([§7.6](#76-touch-gestures-key-mapping)) |
| `0x0109` | none | `[n]` + n × `[who][flags]` | **Wear / case status** ([§7.10](#710-in-ear--case-status)) |
| `0x010B` | none | `[colorId]` | Earbud color ID |
| `0x010C` | `01 01` = ANC mode; `02 01` = ANC long-press cycle | `[action][type][value]` | **Noise control state** ([§7.1](#71-noise-control-anc--transparency)) |
| `0x010D` | `[n] f1 f2 …` (switch feature IDs) | `[n]` + n × `[feature][on]` | **Switch features** ([§6.5](#65-switch-features-used-with-0x0403--0x010d)). The Air 5 (`PROTOCOL_STANDARD`) queries all at once with `10 07 06 04 05 0B 08 11 13 18 09 1A 0C 1D 1B 36 26` |
| `0x010F` | none | `[eqId]` | **Current EQ preset** (0–3, or a custom EQ ID) |
| `0x0110` | none | `[0/1]` | Volume enhancer |
| `0x0111` | none | `[value]` | Auto power-off |
| `0x0112` | n/a | multi-connect list | Dual-connection device list ([§7.12](#712-dual-device-connection-multipoint)) |
| `0x0115`, `0x0116`, `0x0118`, `0x011A`, `0x011E`, `0x011F` | n/a | n/a | Hearing ID / personalized ANC / ear-scan (not in the Air 5 UI) |
| `0x0120` | none | `[value]` | ⚠️ unknown setting (the app stores it as UI setting type 43) |
| `0x0122` | none | EQ list ([§7.5](#75-custom-eq)) | **All EQ presets + custom EQs** |
| `0x0124` | none | `[min][max][cur][type]` | **Dynamic bass level** |
| `0x0128` | none | `[n]` + n × `[who][u32le seconds?]` | Usage time ⚠️ unit unverified |
| `0x0129` | `[n] ids…` | `[n]` + n × `[id][u32le]` | Status-feature query |
| `0x012A` | `[id]` | `[id][u32le]` | Feature detection |
| `0x012C` | none | `[n]` + n × `[min][max][cur][type]` | Bass-engine list |
| `0x0131` | none | `[type][status]` | AI assistant state |

### 6.2 Set commands (`0x04xx`, reply = `cmd | 0x8000` + `[status]`)

| Cmd | Data | Meaning |
|---|---|---|
| `0x0400` | `[0/1]` | **Find mode** ("ring the buds"). ⚠️ The Air 5 UI hands "Find my earbuds" to a separate OPPO system app, so this path is unverified |
| `0x0401` | `[n]` + n × `[side][button][action][function]` | **Set gestures** ([§7.6](#76-touch-gestures-key-mapping)) |
| `0x0403` | `[feature][0/1]` | **Switch a feature on/off** ([§6.5](#65-switch-features-used-with-0x0403--0x010d)) |
| `0x0404` | `[action][type][value]` | **Noise control** ([§7.1](#71-noise-control-anc--transparency)) |
| `0x0405` | `[0/1]` | **Earbud fit test** stop/start ([§7.9](#79-earbud-fit-test)) |
| `0x0406` | `[eqId]` | **Select EQ preset** |
| `0x0407` | `[0/1]` | **Volume enhancer** ("high volume") |
| `0x040A` | `[value]` | Auto power-off time ⚠️ unit unverified |
| `0x040B` | `01` + MAC (6 bytes, **reversed** / little-endian) + `[action]` | Multipoint action on a phone (action 0/1/2, ⚠️ likely disconnect/connect/forget) |
| `0x040D` | `[kind][on]` (+ extra) | Detection actions (kind 2 = hearing test, 3, 4 = ear scan + `u32` ID) |
| `0x040E`, `0x0411`, `0x0412`, `0x0415` | various | Hearing-ID / personalized-ANC data (not in the Air 5 UI) |
| `0x0418` | see [§7.5](#75-custom-eq) | **Add / modify / delete custom EQ** |
| `0x041B` | `[min][max][cur]` (+ `[type]`) | **Dynamic bass level** |
| `0x041E` | `[0/1]` | Spatial audio source (1 = phone's) |
| `0x0428` | `[a][b]` | ⚠️ unknown earbud setting |
| `0x042C` | `[x]` | ⚠️ unknown |

### 6.3 Notification commands (`0x02xx`)

| Cmd | Direction | Data |
|---|---|---|
| `0x0200` | app → buds | none; reply `[status][n][eventId…]` lists the supported events |
| `0x0201` | app → buds | `[eventId]`: subscribe |
| `0x0202` | app → buds | `[eventId]`: read current value; reply is `[status]` + event body (as below) |
| `0x0203` | app → buds | `[eventId]`: unsubscribe |
| `0x0204` | **buds → app** | `[eventId][body…]`: an event ([§8](#8-unsolicited-messages-from-the-earbuds)) |
| `0x0205` | app → buds | `[n][eventId…]`: subscribe to many at once (if supported) |

### 6.4 Requests from the earbuds (`0x05xx`)

| Cmd | Data from buds | What the app does |
|---|---|---|
| `0x0500` | none | **Replies `0x8500` with `00` + `u32le unix_time_seconds`**: the buds ask for the clock |
| `0x0502` | `[5]` or `[6]` | Find-phone start (5) / stop (6) ⚠️ the mapping between 5 and 6 is inferred |
| `0x0503` | `[n]` + n × `[feature][on]` | A switch feature changed on the buds (e.g. game mode toggled by a gesture) |
| `0x0504` | `[eqId]` | EQ preset changed |
| `0x0506` | EQ list | EQ list changed |
| `0x0508` | `[min][max][cur][type]` | Dynamic bass changed |
| `0x050E` | usage-time list | Usage time |
| `0x0516` | bytes | Audio data for the AI features (ignore) |

`0x0402` (also buds-initiated) is answered with `0x8402 [00]` (the app logs it as "start free music").

### 6.5 Switch features (used with `0x0403` / `0x010D`)

| ID | Feature (English UI label) | Air 5? |
|---|---|---|
| 4 (`0x04`) | **Auto play/pause** (in-ear detection) | ✅ |
| 5 (`0x05`) | Power saving mode | |
| 6 (`0x06`) | **Game mode** (low latency) | ✅ |
| 7 (`0x07`) | Stereo / party mode | |
| 8 (`0x08`) | **Auto answer** calls | ✅ |
| 9 (`0x09`) | **Enhance voices** (ANC voice passthrough) | ✅ |
| 11 (`0x0B`) | Personalized hearing | |
| 12 (`0x0C`) | Personalized noise cancellation | |
| 17 (`0x11`) | **Dual-device connection** (multipoint) | ⚠️ (not in the bundled Air 5 UI config, but supported by the stack) |
| 19 (`0x13`) | AI mic state | |
| 24 (`0x18`) | High-definition sound (LHDC/LDAC-style) | |
| 26 (`0x1A`) | **Smart de-wind** (wind-noise reduction) | ✅ |
| 27 (`0x1B`) | Spatial audio | |
| 29 (`0x1D`) | **Dynamic bass** on/off | ✅ |
| 38 (`0x26`) | ⚠️ unknown | |
| 54 (`0x36`) | Bass Boost+ (virtual bass) | |

### 6.6 Capability bitmap from `0x0100`

Reply: `[status][b0][b1]…`. Capability index `i = 8 × byteIndex + bitIndex` (bit 0 = LSB). Each index unlocks these command IDs (`Protocol.b2`):

| idx | Commands | | idx | Commands |
|---|---|---|---|---|
| 0 | 0105 | | 22 | 0205 |
| 1 | 0106 | | 23 | 0F00 |
| 2 | 0107 | | 25 | 0118, 0411 |
| 3 | 0108, 0401 | | 26 | 011A, 0412 |
| 4 | 0109 | | 29 | 0112, 040B |
| 5 | 0400 | | 30 | 011E, 011F, 0415 |
| 6 | 0402 | | 32 | 0120 |
| 7 | 010D, 0403 | | 34 | 0122, 0418 |
| 8 | 010C, 0404 | | 38 | 0124, 041B |
| 9 | 0405 | | 43 | 041E |
| 10 | 0406, 010F | | 46 | 0128, 050E |
| 11 | 0110, 0407 | | 54 | 012C |
| 13 | 0408 | | 58 | 0131, 0428 |
| 14 | 0409 | | 60 | 042C |
| 15 | 040A, 0111 | | | |
| 19 | 040E, 040D, 0115, 0116 | | | |

Always allowed: `0100 0101 0102 0103 0104 010B 0F00`.

---

## 7. Feature recipes for Buds Air 5

### 7.1 Noise control (ANC / transparency)

**Set:** `0x0404` with data `[0x01][0x01][mode]` (`action = 1` = "noise mode", `type = 1`). Source: `TLHeadsetConnectionImp.O5()` → `SetCommandManager.a()`.

| UI label | Device `mode` byte |
|---|---|
| **Noise cancellation** (Max) | `0x08` |
| **Off** ("Normal") | `0x01` |
| **Transparency** | `0x02` |
| ANC strength **Mild** | `0x04` |
| ANC strength **Moderate** | `0x10` |
| ANC strength **Max** | `0x08` |
| ANC strength **Smart** (adaptive) | `0x20` |

So "ANC on" is just one of the strength values; pick Max (`08`) as the default "on". (The app's internal values differ: it converts UI `1/2/4/8/16/32` to device `8/1/2/4/16/32`. Use the device bytes above.)

**Read:** `0x010C` with data `01 01`. Reply data is `[status][action][type][mode]`, where `action = 1` and `mode` is the same table. The buds also push changes as **event 3** ([§8](#8-unsolicited-messages-from-the-earbuds)) when the user long-presses.

**Long-press cycle** (which modes a long press cycles through): `0x0404` with `[0x02][0x01][mask]` for `PROTOCOL_STANDARD` models such as the Air 5. `mask` is the OR of the device mode bits:

| Cycle | mask |
|---|---|
| ANC ↔ Off | `0x09` |
| ANC ↔ Transparency | `0x0A` |
| Off ↔ Transparency | `0x03` |
| ANC → Off → Transparency | `0x0B` |

Read it with `0x010C 02 01` (reply action = 2).

**Related switches** (`0x0403 [feature][on]`): Enhance voices = `09`, Smart de-wind = `1A`.

### 7.2 Game mode (low latency)

`0x0403 06 01` (on) / `0x0403 06 00` (off). State: `0x010D` reply or `0x0503` push.

### 7.3 Auto play/pause (in-ear detection), Auto answer

- Auto play/pause: `0x0403 04 01|00`
- Auto answer: `0x0403 08 01|00`

### 7.4 EQ presets

`0x0406 [eqId]` selects one; `0x010F` reads it; the buds push `0x0504` on change.

| eqId | English UI label (resource name) |
|---|---|
| `0` | **Nature Balance** (`headset_pure_raw`) |
| `1` | **Bass Boost** (`headset_deep_bass`) |
| `2` | **Clear Vocals** (`headset_pure_voice`) |
| `3` | **Clear Bass** (`headset_pure_bass`) |
| other | a custom EQ's ID ([§7.5](#75-custom-eq)) ⚠️ |

### 7.5 Custom EQ

**Read all EQs:** `0x0122` → reply `[status][count]` then `count` records:

```
[isSelected u8][min i8][max i8][eqId u8][nameLen u8][name UTF-8 × nameLen][bands u8] then bands × ( [freq u16le][gain i8] )
```

**Add / modify / delete:** `0x0418`:

```
[action][min][max][eqId][nameLen][name UTF-8…][bands] then bands × ( [freq u16le][gain i8] )
```

`action`: `1` = add, `2` = modify, `3` = delete (`5` = a special 5-byte zero form). Reply data: `[status][eqId]`. Gains are signed bytes in the `min..max` range the buds report. The app re-reads `0x0122` and `0x010F` after a set.

### 7.6 Touch gestures (key mapping)

**Read:** `0x0108` (data: the list in [§6.1](#61-query-commands-0x01xx-reply--cmd--0x8000)). **Write:** `0x0401` with `[count]` followed by `count` 4-byte records:

```
[side] [button] [action] [function]
side:     1 = left, 2 = right, 4 = both (used only for "both long-press")
button:   1 (touch area)
action:   1 = single tap, 2 = double tap, 3 = triple tap,
          4 = long-press 1 s, 5 = long-press 2 s, 6 = long-press 3 s
function: see table
```

| Function | Code | Air 5 allows on |
|---|---|---|
| Off / none | `0x00` | all |
| Play / pause | `0x01` | double |
| Voice assistant | `0x03` (`0x04` on some ROMs) | double, triple, long |
| Previous track | `0x05` | triple |
| Next track | `0x06` | double, triple |
| Noise control (cycle, see [§7.1](#71-noise-control-anc--transparency)) | `0x08` | long |
| Volume up | `0x0B` | triple |
| Volume down | `0x0C` | triple |
| Switch device (multipoint) | `0x0D` | triple |
| Game mode toggle | `0x11` | triple, long |
| AI (translate etc.) | `0x1A`, `0x1B`, `0x1F` | n/a |

Examples:

```
Left double-tap = next track:     0x0401  01  01 01 02 06
Right triple-tap = volume up:     0x0401  01  02 01 03 0B
Right long-press = noise control: 0x0401  01  02 01 04 08
```

The app sends one record per change (`count = 1`). Several at once should also work, since the format allows it.

### 7.7 Dynamic bass

- On/off: `0x0403 1D 01|00`
- Level: read `0x0124` → `[status][min][max][cur][type]`; set `0x041B [min][max][cur]` (+ `[type]` if the buds reported one). Send back the `min`/`max` you read.

### 7.8 Volume enhancer (India region only in the UI)

`0x0407 [0/1]`; read `0x0110`.

### 7.9 Earbud fit test

1. Ask the user to wear both buds; start: `0x0405 01`.
2. Results arrive as **event 4** on `0x0204`: `04 [side][status] [side][status]` (side 1 = left, 2 = right).
3. Stop: `0x0405 00`.

`status`: values `0`–`5` (`COMPACT_STATUS`). The app treats `0`/`1` as "no result yet / testing" and `2`+ as a result. ⚠️ The exact good/poor-fit meaning of 2–5 needs a capture (likely 2 = good, 3 = poor; 4/5 = not worn / error).

### 7.10 In-ear / case status

`0x0109` reply or **event 2**: `[n]` + n × `[who][flags]`, with who 1 = left, 2 = right, 3 = case.

| flag bit | meaning (as decoded by `StatusInfo`) |
|---|---|
| bit0 == 0 | ⚠️ in ear / worn |
| bit1 == 1 | ⚠️ in case |
| bit2 == 0 | ⚠️ connected / present |

The bit meanings are inferred from field order, not names. Verify with a capture.

### 7.11 Battery

`0x0106`, or **event 1** (pushed automatically): `[n]` + n × `[who][level]`. who: 1 = left, 2 = right, 3 = case. `level & 0x7F` = %, bit 7 = charging.

### 7.12 Dual-device connection (multipoint)

Switch: `0x0403 11 01|00`. Device list: `0x0112`, or event 6. Each element:

```
[MAC 6 bytes reversed][elemLen][state][flag][nameLen][name…]
```

Act on one phone: `0x040B 01 <MAC reversed> [action]`.

### 7.13 Things that are *not* on the earbud link

- **Dolby Atmos**: opens the phone's own Dolby settings (`DeviceUtils.d()`); nothing is sent to the buds.
- **Find my earbuds, Themes, gesture help**: the app launches an external OPPO/ColorOS system app (`com.oplus.melody.ACTION_FUN_PAGE`), whose code is not in this APK. `0x0400 [1]` "find mode" exists in the protocol and is the likely way to ring the buds ⚠️.
- **Camera / take photo**: phone-side, driven by button events.
- **Firmware updates**: downloaded from realme's servers and sent over `0x03xx`. Out of scope, and risky.

---

## 8. Unsolicited messages from the earbuds

After subscribing ([§5](#5-connection--startup-sequence) step 4), the buds send `0x0204 [eventId][body…]` (no reply needed):

| eventId | Body | Meaning |
|---|---|---|
| `0x01` | `[n]` + n × `[who][lvl]` | Battery ([§7.11](#711-battery)) |
| `0x02` | `[n]` + n × `[who][flags]` | Wear / case status |
| `0x03` | `[action][type][mode]` (or 2 bytes `[action][mode]`) | Noise-control mode changed |
| `0x04` | `[side][status][side][status]` | Fit-test result |
| `0x05` | `[?][on]` | Game mode changed |
| `0x06` | multi-connect list | Multipoint devices changed |
| `0x07` | `[?][on]` | Stereo/party mode changed |
| `0x08` | `[kind][value]` | Hearing test progress |
| `0x0B` | n/a | Personalized-ANC result |
| `0x0E` | ear-scan result | n/a |
| `0x0F` | `u16le flags` + data | AI mic/state |
| `0xF1` | `[side][button][action][function][scene][opts…]` | **Button-press event**: which gesture was performed (useful for custom actions in your app!) |

Plus the `0x05xx` requests in [§6.4](#64-requests-from-the-earbuds-0x05xx). **Always answer `0x0500` with the time.**

---

## 9. Reference implementation (Python)

This codec was written from the decompiled framing. Its encoder output was checked to match the byte layout the app builds (`AA 0A 00 00 04 04 05 03 00 01 01 08` for "ANC Max"). It has **not** been run against real buds.

```python
import socket, struct, time

SPP_UUID = "00001101-0000-1000-8000-00805f9b34fb"

def varint(n: int) -> bytes:
    out = bytearray()
    while True:
        b, n = n & 0x7F, n >> 7
        out.append(b | (0x80 if n else 0))
        if not n:
            return bytes(out)

def read_varint(buf: bytes, off: int):
    val = shift = 0
    while True:
        b = buf[off]; off += 1
        val |= (b & 0x7F) << shift
        if not b & 0x80:
            return val, off
        shift += 7

def make_packet(cmd: int, tid: int, data: bytes = b"") -> bytes:
    return struct.pack("<HBH", cmd, tid, len(data)) + data

def make_frame(pkt: bytes) -> bytes:              # single, unfragmented frame
    return b"\xAA" + varint(len(pkt) + 2) + b"\x00\x00" + pkt

class FrameReader:
    """Reassembles 0xAA frames (and fragments) from an RFCOMM byte stream."""
    def __init__(self):
        self.buf = bytearray(); self.frag = bytearray()
    def feed(self, data: bytes):
        self.buf += data
        out = []
        while True:
            i = self.buf.find(0xAA)
            if i < 0: self.buf.clear(); break
            del self.buf[:i]
            if len(self.buf) < 3: break
            ln, p = read_varint(self.buf, 1)
            if len(self.buf) < p + ln: break
            ftype = self.buf[p] & 3
            body = bytes(self.buf[p + 2:p + ln]) if ftype == 0 else bytes(self.buf[p + 3:p + ln])
            del self.buf[:p + ln]
            if ftype == 0:
                out.append(body)
            else:
                self.frag += body
                if ftype == 3:
                    out.append(bytes(self.frag)); self.frag.clear()
        pkts = []
        for b in out:
            cmd, tid, dlen = struct.unpack_from("<HBH", b)
            pkts.append((cmd, tid, b[5:5 + dlen]))
        return pkts

class Buds:
    def __init__(self, mac: str, channel: int):
        self.s = socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM)
        self.s.connect((mac, channel))   # channel: `sdptool browse <mac>` -> "Serial Port"
        self.tid = 0; self.rx = FrameReader()

    def send(self, cmd: int, data: bytes = b"") -> int:
        tid = self.tid; self.tid = (self.tid + 1) & 0xFF
        self.s.send(make_frame(make_packet(cmd, tid, data)))
        time.sleep(0.05)                 # the app waits 50 ms between frames
        return tid

    def poll(self, timeout=1.0):
        self.s.settimeout(timeout)
        try:
            pkts = self.rx.feed(self.s.recv(1024))
        except socket.timeout:
            return []
        for cmd, tid, data in pkts:
            if cmd == 0x0500:            # buds ask for the time
                self.s.send(make_frame(make_packet(0x8500, tid, b"\x00" + struct.pack("<I", int(time.time())))))
        return pkts

# --- example ---
# b = Buds("AA:BB:CC:DD:EE:FF", channel=<from sdptool>)
# b.send(0x0100); print(b.poll())            # capabilities
# b.send(0x0106); print(b.poll())            # battery
# b.send(0x0404, bytes([1, 1, 0x08]))         # ANC Max
# b.send(0x0404, bytes([1, 1, 0x02]))         # Transparency
# b.send(0x0406, bytes([1]))                  # EQ: Bass Boost
# b.send(0x0403, bytes([0x06, 1]))            # Game mode on
```

---

## 10. Building your app

Suggested architecture (any platform):

```
BluetoothTransport  (RFCOMM socket, 50 ms write pacing, read loop)
        │ bytes
FrameCodec          (0xAA frames, varint, fragmentation)          §4.2
        │ packets
PacketRouter        (tid counter, match cmd|0x8000+tid, timeouts,
                     auto-reply to 0x0500, dispatch 0x0204 events) §4.1, §8
        │ typed calls / events
BudsAir5Model       (ANC, EQ, gestures, switches, battery …)       §7
        │ state flows
UI
```

Tips:

- **Android (Kotlin):** run the socket on a background thread or coroutine. Expose state as `StateFlow`. A foreground service of type `connectedDevice` lets you keep the link alive for a quick-settings tile or widget (e.g. one-tap ANC toggle). There are no runtime permissions besides `BLUETOOTH_CONNECT`. The official app also requests location, contacts, SMS and more, and **none of that is needed**.
- **Timeouts:** the official app retries via `PacketTimeoutProcessor`. A simple approach is a 2–3 s timeout per request with one retry.
- **Only one SPP client at a time.** Close the official app (or force-stop it) while testing, or it may hold the RFCOMM channel.
- **Model detection:** match the Bluetooth device name (`"realme Buds Air 5"`). Optionally confirm with `0x0105` versions or the capability bitmap.
- **Consider contributing to [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge)**, the established open-source (AGPL) Android app for wearables and earbuds. Adding a realme "TL" device there could reach more users than a standalone app.
- **Multi-model:** most realme buds in [Appendix B](#appendix-b-other-models-using-the-tl-stack) share this exact protocol. Drive your UI from the capability bitmap (`0x0100`) and the notification list (`0x0200`) rather than hard-coding per model.

Legal/ethical note: this document describes a wire protocol for **interoperability** with hardware you own. Don't copy realme's code, images, sounds or trademarks into your app. Write your own implementation from this spec, and make clear your app is unofficial.

---

## 10a. Verified on real hardware (2026-12-19)

Tested with OpenBuds against a real Buds Air 5 (firmware not recorded) from an Android 14 phone, with realme Link not running.

| What | Result |
|---|---|
| `0x0100` capabilities | Reply `00 BF 0F 5A 00` |
| `0x0101` MTU | Reply `00 58 02` (600) |
| `0x0200` notification list | **No reply at all.** The buds push `0x0204` events (battery, game mode) and `0x050E` usage time anyway, without any subscription. Don't block startup on it. |
| `0x0106` battery | `00 03 01 5A 02 5A 03 00`: L 90 %, R 90 %, case **0 = not reported** while the buds are out of the case |
| `0x0109` wear status | `00 03 01 03 02 03 03 04` while worn: L `03`, R `03`, case `04` (bit meanings still inferred) |
| `0x0404 01 01 <mode>` | All six modes work: `01` Off, `02` Transparency, `04` Mild, `08` Max, `10` Moderate, `20` Smart. Read back with `0x010C 01 01` matches. |
| `0x0404` status **`0x0E`** | Returned for every noise-control change **while the buds are not being worn**. Same bytes succeed once worn. |
| `0x0406 [eq]` | Works (status `00`); the setting persists across reconnects |
| `0x0403 06 01` (game mode) | Works; the buds also push event `0x0204 05 01` |
| `0x0401 01 01 01 03 06` (left triple tap = next) | Accepted (status `00`) |
| `0x010D`, `0x0108`, `0x010F` | Replies parse as documented. `0x0108` also returns action `01` (single tap) entries, function `00`. |

## 11. Unknowns and how to verify

| Item | Status |
|---|---|
| Whether firmware rejects commands sent before the `0x0100` handshake | Unknown; do the handshake |
| Fit-test status codes 2–5 meaning | Inferred |
| Wear-status flag bits | Inferred from field order |
| `0x0102`, `0x0103`, `0x0104`, `0x0120`, `0x0428`, `0x042C`, switch feature 38 | Unknown purpose |
| Find earbuds via `0x0400` | Present in protocol; the Air 5 UI uses an external app |
| Usage-time units; auto power-off units | Unverified |

**How to confirm quickly with a capture:** on an Android phone, enable *Developer options → Enable Bluetooth HCI snoop log*, toggle Bluetooth, use the official realme Link app to change each setting, then pull the bug report (`adb bugreport`). Open `btsnoop_hci.log` in Wireshark and filter `btrfcomm`. Look for payloads starting with `aa`. Each UI action should show the exact frames described here.

---

## Appendix A: Buds Air 5 feature config

`assets/headsetRusConfig/dn4PRxdiX3hnEQdmbRkdQE5cEEFjbQwA` (decodes to "realme Buds Air 5"), abridged:

```json
{
  "androidConfig": { "modelId": "062012", "sdkVendor": "VENDOR_TL", "sppUUIDType": "TYPE_DEFAULT", "delaySppConnect": "0", "supportMyDevice": "1" },
  "productAttr":   { "deviceType": "TYPE_TWS", "noiseControlProtocol": "PROTOCOL_STANDARD", "pullSwitchProtocol": "PROTOCOL_STANDARD", "singleHeadsetBasic": "BATTERY" },
  "viewItems": [
    "GROUP_DEVICE_3D", "GROUP_HEADER_BATTERY",
    { "GROUP_NOISE_CONTROL": [
        { "GROUP_NOISE_CONTROL_MODE": ["ITEM_NOISE_REDUCTION", "ITEM_NOISE_CLOSE", "ITEM_NOISE_TRANSPARENT"] },
        { "GROUP_NOISE_CONTROL_MODE_LIST": ["ITEM_SMART_REDUCTION", "ITEM_DEEP_REDUCTION", "ITEM_MEDIUM_REDUCTION", "ITEM_LIGHT_REDUCTION"] },
        "ITEM_NOISE_CONTROL_STRENGTHEN_VOICE", "ITEM_NOISE_CONTROL_WIND_NOISE" ] },
    { "GROUP_SOUND_EFFECT": ["ITEM_SOUND_EFFECT_CONFIG", "ITEM_DYNAMIC_LOW_SOUND", "ITEM_SOUND_ENHANCE (region 3 only)", "ITEM_DOLBY_ATMOS"] },
    { "GROUP_OTHER": ["ITEM_GAME_MODE", "ITEM_COMPACTNESS_DETECT", "ITEM_KEY_SETTING",
        { "ITEM_MORE": ["ITEM_SMART_PLAY_PAUSE", "ITEM_AUTO_ANSWER", "ITEM_TAKE_PHOTO", "ITEM_SEARCH_HEADSET", "ITEM_FIND_PHONE", "ITEM_PERSONALIZED_THEME", "GROUP_USE_TIME"] } ] },
    { "GROUP_KEY_LEFT / GROUP_KEY_RIGHT": {
        "ITEM_ACTION_DOUBLE_CLICK":  ["VALUE_PLAY_PAUSE", "VALUE_NEXT_SONG", "VALUE_AUDIO_ASSISTANT", "VALUE_OFF"],
        "ITEM_ACTION_TRI_CLICK":     ["VALUE_PRE_SONG", "VALUE_NEXT_SONG", "VALUE_VOLUME_INCREASE", "VALUE_VOLUME_REDUCE", "VALUE_CHANGE_DEVICE", "VALUE_AUDIO_ASSISTANT", "VALUE_GAME_MODEL", "VALUE_OFF"],
        "ITEM_ACTION_LONG_CLICK_1S": ["VALUE_NOISE_REDUCTION", "VALUE_AUDIO_ASSISTANT", "VALUE_GAME_MODEL", "VALUE_OFF"],
        "long-press noise cycle options": ["ITEM_NOISE_REDUCTION", "ITEM_NOISE_CLOSE", "ITEM_NOISE_TRANSPARENT"] } }
  ],
  "headsetDetectConfig": ["tws_pair", "touch", "horn", "microphone", "noisereduction", "in_out_of_ears", "box_communication", "antenna"]
}
```

Mapping UI option names → device function codes (`ParamsConverter.A` + `ItemFactory.f`):

| UI option | App value | **Device function byte** |
|---|---|---|
| VALUE_OFF | 0 | `0x00` |
| VALUE_PLAY_PAUSE | 1 | `0x01` |
| VALUE_NEXT_SONG | 2 | `0x06` |
| VALUE_PRE_SONG | 3 | `0x05` |
| VALUE_AUDIO_ASSISTANT | 4 | `0x03` (`0x04` on some ROMs) |
| VALUE_NOISE_REDUCTION | 5 | `0x08` |
| VALUE_CHANGE_DEVICE | 6 | `0x0D` |
| VALUE_GAME_MODEL | 7 | `0x11` |
| VALUE_VOLUME_INCREASE | 8 | `0x0B` |
| VALUE_VOLUME_REDUCE | 9 | `0x0C` |

---

## Appendix B: Other models using the TL stack

All bundled configs use `VENDOR_TL`. Most use the standard SPP UUID; three use the "self protocol" UUID.

| Name | modelId | SPP UUID |
|---|---|---|
| realme Buds Air 3S | 061012 | default |
| **realme Buds Air 5** | **062012** | default |
| realme Buds Air 5 Pro | 061C12 | default |
| realme Buds Air6 / Air6 Pro | 063412 / 063012 | default |
| realme Buds Air7 / Air7 Pro | 064812 / 064C12 | default |
| realme Buds Air8 / Air8 Pro | 066812 / 066C12 | default |
| realme Buds Clip | 065C12 | default |
| realme Buds N1 / N1 Pro | 064012 / 063812 | default |
| realme Buds T01 | 064412 | self-protocol |
| realme Buds T02 | 065052 | default |
| realme Buds T110 | 062812 | self-protocol |
| realme Buds T200 / T200 Lite / T200x | 065452 / 065052 / 065852 | default |
| realme Buds T300 / T300 Pro / T310 | 062412 / 066452 / 063C12 | default |
| realme Buds T500 Pro / T500 Pro HP Ed | 066452 / 067452 | default |
| realme Buds Wireless 3 / 3 Neo / 5 ANC / 6 Neo | 050812 / 050C12 / 051412 / 051812 | default |
| realme TechLife Buds / T200 Lite / T500 / T500 Pro | 066012 / 067C52 / 067052 / 067852 | default |
| realme TechLife Wireless Z3 / Z3ANC | 051C52 / 052052 | default |
| DIZO Buds Z Power | n/a | self-protocol |

Feature sets differ per model. Read each model's `viewItems` or rely on the capability bitmap.

---

## Appendix C: Where things live in the APK

For anyone re-deriving or extending this (class names are as decompiled, many members obfuscated):

| Topic | Class |
|---|---|
| Vendor/stack selection | `com.realme.iot.headset.manager.HeadsetManagerFactory`, `com.realme.iot.common.model.rus.headset.HeadsetLocalRusConfigManager` |
| Config filename decoding | `com.realme.iot.common.security.ConstantEncrypt` |
| SPP socket + UUIDs | `…headset.tl.internal.connect.br.BRClientConnection`, `…connect.common.BaseBRDevice`, `…ld.util.LDConstant` |
| Link framing | `…tl.internal.message.wrapper.OPPOv1Wrapper`, `…message.transceiver.TLVDataProcesser`, `…internal.DeviceConnectionImpl` |
| Packet header / IDs | `…tl.protocol.packet.Packet`, `PacketFactory`, `Protocol` |
| Query cmds + parsers | `…tl.protocol.commands.PollCommandManager`, `CommandUtil` |
| Set cmds | `…tl.protocol.commands.SetCommandManager` |
| Notifications | `…tl.protocol.commands.NotificationCommandManager` |
| Buds→phone requests | `…tl.protocol.commands.RequestCommandManager` |
| UI setting → command mapping | `…headset.tl.TLHeadsetConnectionImp` (`J3()` dispatcher, handler `AnonymousClass2`), `…tl.ParamsConverter` |
| UI items, option values | `…headset.utils.ItemFactory`, `…headset.contract.bean.SettingsInfo` |
| EQ preset names | `…headset.activity.customeq.AllEqActivity` |
