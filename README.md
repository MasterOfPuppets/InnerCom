# InnerCom

A push-to-talk walkie-talkie for your local Wi-Fi network. No internet, no accounts, no ads.

Phones running InnerCom on the same network find each other automatically. Hold the button to talk to one person, or slide up to talk to everyone.

## Features

- **Automatic discovery** over mDNS, with a broadcast fallback for routers that block multicast.
- **Talk to one or to everyone:** with a single peer it is the target; with several, tap one to choose. Press and slide up to talk to everyone.
- **Low latency** audio: Opus 48 kHz mono in 20 ms frames over UDP.
- **Half-duplex** like a real radio: while someone talks, the button is locked.
- **Roger beeps and vibration** when talks start and end, with adjustable volume.
- **Works with the screen locked** through a foreground service. The notification lets you silence the current talk or open the app.
- **Mute:** silences the whole app and tells the others, who stop sending you audio.
- **Gives way to calls:** phone and VoIP calls pause the intercom, and music is lowered during talks.
- **Speaker or earpiece** output. Wired and Bluetooth headsets take priority.
- **Playful device names** (Docker style), editable, with an option to get a new one on each launch.
- **On/off switch** that takes the device off the network and tells the others at once.
- Light and dark theme.

## Requirements

- Android 8.0 (API 26) or later.
- All devices on the same Wi-Fi network (or on the hotspot of one of them).
- The network must let devices talk to each other. Guest networks and routers with *client/AP isolation* block this; the app warns when it happens.

## Installing

Download the APK from the [Releases](../../releases) page and open it on the phone. Android will ask you to allow installing apps from that source.

On first launch the app explains each permission before asking for it:

| Permission | Why |
|---|---|
| Microphone | To talk. The microphone is only open while you hold the button. |
| Nearby devices / local network (Android 17+) | To find and reach other phones on the network. |
| Notifications (Android 13+) | To show that the intercom is running in the background. |
| Battery optimization exemption | So Android does not cut the network while the screen is locked. On Samsung, also keep the app out of *Sleeping apps*. |

## Privacy

Everything stays on your local network. The app has no servers, no analytics and no crash reporting, and it never stores audio. Backups are disabled, so the device identity is never copied to another phone.

## Building from source

The Opus codec is a git submodule, so clone with:

```sh
git clone --recurse-submodules https://github.com/MasterOfPuppets/InnerCom.git
```

(or run `git submodule update --init` in an existing clone).

You need the Android SDK and JDK 17 or later (the JDK bundled with Android Studio works). Gradle installs the required NDK and CMake versions on first build.

```sh
./gradlew assembleDebug                     # build
./gradlew :core:test testDebugUnitTest      # unit tests
./gradlew lint                              # lint
```

## Project structure

| Module | Contents |
|---|---|
| `core` | Pure Kotlin/JVM: domain models, use cases and the network protocol. No Android dependencies, so it can later become Kotlin Multiplatform. |
| `app` | Android: Compose UI, foreground service, mDNS, UDP, audio and the Opus JNI bridge. |
| `third_party/opus` | libopus, built from source with the NDK. |

The wire protocol is documented in [`docs/protocol.md`](docs/protocol.md). It is the contract for future clients on other platforms.

## Roadmap

Planned, not implemented yet:

- **Other platforms**, in this order:
  1. A browser bridge: a device on the network serves a web page and relays its audio, so iPhones and other devices can join from the browser without installing anything.
  2. A desktop version.
  3. Android TV as a listen-only device.
  4. A native iOS app, if it proves feasible.
- Named channels with PIN and end-to-end encryption.
- Toggle, VOX and full-duplex modes, and replay of the last message.
- Hardware button mapping, Wi-Fi Direct and a silent visual alert for muted devices.

See [`spec.md`](spec.md) for details.

## License

[MIT](LICENSE). libopus is distributed under its own BSD license, in `third_party/opus`.
