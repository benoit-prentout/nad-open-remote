<p align="center"><img src="docs/banner.png" alt="Remote for NAD C 338" width="100%"></p>

<p align="center"><img src="docs/logo.png" alt="" width="96"></p>

# Remote for NAD C 338

A free, ad-free, open-source Android remote for the **NAD C 338** integrated amplifier, built on the amp's network control port (TCP 30001).

> **Unofficial.** Not affiliated with, endorsed by or sponsored by NAD Electronics or Lenbrook. "NAD" is their trademark, used here only to say which amplifier the app is for.

**Web page:** [English](https://benoit-prentout.github.io/remote-for-nad-c338/) · [Français](https://benoit-prentout.github.io/remote-for-nad-c338/fr/) · [Deutsch](https://benoit-prentout.github.io/remote-for-nad-c338/de/) · [Español](https://benoit-prentout.github.io/remote-for-nad-c338/es/) · [Italiano](https://benoit-prentout.github.io/remote-for-nad-c338/it/) · [Nederlands](https://benoit-prentout.github.io/remote-for-nad-c338/nl/) · [简体中文](https://benoit-prentout.github.io/remote-for-nad-c338/zh/)

Tested only on a **NAD C 338** (firmware 1.76). Other models are not supported. The C 328 cannot work: it has no Wi-Fi or Ethernet. If you try another networked NAD amp with *Add by address*, [tell us how it behaves](https://github.com/benoit-prentout/remote-for-nad-c338/issues/new?template=amp-report.yml).

Formerly *NAD Open Remote*, then *Remote for NAD amps*. Not related to the OpenRemote IoT platform.

## Screenshots

<p align="center">
  <img src="docs/screenshots/graphite.png" width="24%" alt="Remote in the graphite finish, sources in the display">
  <img src="docs/screenshots/one-button-per-source.png" width="24%" alt="Remote with one button per source">
  <img src="docs/screenshots/light.png" width="24%" alt="Remote in the light finish">
  <img src="docs/screenshots/menu.png" width="24%" alt="Settings">
</p>
<p align="center"><img src="docs/screenshots/landscape.png" width="98%" alt="Remote in landscape"></p>

## Features

- Power, volume, mute, source (Streaming, Bluetooth, TV, Phono, Coax 1/2, Optical 1/2), Bass EQ, auto-sense, auto standby, display brightness.
- Laid out like the amp's own front panel: display with seven-segment volume, domed buttons, smooth volume knob, blue or amber power light.
- Two source layouts: names to tap in the display (default), or one button per source.
- Volume knob with live control and a haptic tick per dB; finer steps at high volume.
- Volume limit: the knob, − and + and the phone buttons never raise the volume above it. If the amp is already louder, the display shows the real volume and LIMIT lights up.
- Finds the amp on your network by itself (scans Wi-Fi and Ethernet only, no mDNS needed), lists several amps if there are several, or connect by address / URL.
- Usable with a screen reader: every control says its name and state.
- Stays connected: keep-alive pings, fast reconnect, connection log (with Wi-Fi strength) to diagnose drops.
- Phone volume buttons control the amp (app open), optionally also in the background and with the screen off (opt-in; uses a small foreground service and plays an inaudible silent sound so Android routes the buttons).
- Finishes: graphite, pure black, light, or automatic with the phone. Portrait, landscape and tablets. English and French.
- No ads, no analytics, no accounts. Network traffic: your amp, plus an optional once-a-day check of the GitHub releases page for a newer version (switch in Settings; updates are never installed automatically).

## Install

Grab the signed APK from the [Releases page](https://github.com/benoit-prentout/remote-for-nad-c338/releases/latest), or build it yourself.

Coming from 0.1.x (*NAD Open Remote*)? This is a separate app: install it, then uninstall the old one.

```bash
./gradlew :protocol:test :app:assembleDebug   # needs the Android SDK (platform 37.1); JDK 17 is fetched if missing
```

The APK ends up in `app/build/outputs/apk/debug/`.

### Releasing (maintainer)

Set `versionCode` and `versionName` in `app/build.gradle.kts`, add the matching section to [CHANGELOG.md](CHANGELOG.md) and merge to `main`. Then run **Actions > Release** and approve it: the APK is built, signed and published with those notes. The signing key lives in the secrets of the `release` environment, out of reach of the build itself.

## How it works

The amp answers a simple text protocol on TCP port 30001, see [PROTOCOL.md](PROTOCOL.md). The `protocol` module is plain Kotlin (no Android dependency) and has tests against a fake amp; the `app` module is Jetpack Compose with Material 3.

This is a clean-room implementation: the protocol was observed on a real C 338 and from the amp's own responses. No code or resources from any other app were used.

The web page is built from `site/` (texts in `site/text.json`): run `python3 site/build.py` after a change, never edit `docs/**/index.html` by hand.

## Limits

- The amp has no network playback commands, no Bluetooth visibility control, and ignores writes to `ControlStandby` and `AnalogGain` (shown read-only).
- Background volume buttons cost a little battery; turn them off in Settings if you do not need them.
- Android 8.0 (API 26) or newer.

## License

GPL-3.0-or-later, see [LICENSE](LICENSE).
