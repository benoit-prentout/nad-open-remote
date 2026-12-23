# Changelog

## 0.2.0

> **Updating from 0.1.x: uninstall the old app first.** The key that signed the earlier versions is lost, so this one is signed with a new key and Android will not install it over the old app. Your settings start afresh; the app normally finds your amp by itself. Later updates will install normally.

The remote now looks and works like the front panel of the amp.

**New**

- New main screen: display with seven-segment volume, domed buttons, smooth volume knob, power light (blue when on, amber in standby).
- Two source layouts, in MENU > Sources: tap the names in the display (default), or one button per source.
- Three finishes, graphite, pure black and light, plus automatic. They replace the six themes.
- Full-screen menu. A light on the MENU button tells you when a new version is available.
- Landscape and tablet layouts, larger touch targets, and spoken names and states for screen readers.
- New icon.

**Fixed**

- Quick volume changes could reach the amp in the wrong order and leave it at an older volume.
- With the volume already above your limit, the app showed the limit instead of the real volume. It now shows the real volume, and never raises it further.
- Volume commands waiting during a connection loss are dropped instead of being sent later.
- After choosing another amp, the previous connection could come back by itself, or stay open on the amp for a while.
- The search for an amp kept running after leaving the app, and could scan the mobile network or a VPN. It now covers Wi-Fi and Ethernet only, while the app is on screen.
- The check for updates runs once a day at most, even when it fails.
- After a connection loss, volume buttons wait for the amp's current volume instead of starting from the old one.
- A lost connection is shown after 2.5 seconds; it could take 6.
- Stopping the background volume buttons from the notification also turns the switch off in the app.
- The background notification follows the language chosen in the app.

**Good to know**

- New permission: network state, used to find which connection is Wi-Fi or Ethernet. Android grants it without asking.
- Dracula and the wallpaper-based colors are gone.
