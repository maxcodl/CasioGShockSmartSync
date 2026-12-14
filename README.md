# G-Shock Smart Sync — GBD-200

A personal fork of [izivkov/CasioGShockSmartSync](https://github.com/izivkov/CasioGShockSmartSync), tuned for the **Casio G-Shock GBD-200**.

No Casio ID. No account. Your watch, your phone.

<p align="center">
  <img src="images/gbd-200/time.png" width="200" alt="Time">
  <img src="images/gbd-200/health.png" width="200" alt="Health">
  <img src="images/gbd-200/actions.png" width="200" alt="Actions">
  <img src="images/gbd-200/settings.png" width="200" alt="Settings">
</p>

## Watch

| Model | Status |
|:--|:--|
| Casio G-Shock **GBD-200** | Tested daily |

Other models may work through the upstream app, but are not tested here.

## Features

**Time**
- One-tap time sync, auto timezone when you travel
- World clocks you can add and remove, 12h / 24h
- Calendar events sent to the watch as reminders

**Health**
- Steps, distance, energy and a 7-day goal streak
- Week and month history, stored on the phone
- Step goal, height and weight read from and saved to the watch

**Notifications**
- Calls from the phone, WhatsApp and other apps, with the kind of call ("WhatsApp video call", "missed call")
- Only the apps you pick, newest message only, no repeats
- Emoji turned into symbols the watch can show (♥ ★ ♪ → ●)
- Short app names, per-app labels, test send

**Actions**
- Watch button finds the phone, takes a photo, toggles the flashlight
- Play/pause, next track, voice assistant
- Watch Find Phone can run your actions instead of ringing

**Watch**
- Live GBD-200 picture with the real watch screen
- Battery level and temperature
- Display, sound, light, power saving and alarms from the phone
- No Casio ID, no account, no tracking

## Install

Download the APK from [Releases](https://github.com/maxcodl/CasioGShockSmartSync/releases) and install it on your phone.

## Credits

- **[izivkov](https://github.com/izivkov)** — author of [G-Shock Smart Sync](https://github.com/izivkov/CasioGShockSmartSync) and the [GShockAPI](https://github.com/izivkov/GShockAPI) library this fork is built on.
- **[ExcuseMi](https://github.com/ExcuseMi/CasioGShockSmartSync)** — DW-H5600 health support, UI work, the plugin system and [smartsync-plugins](https://github.com/ExcuseMi/smartsync-plugins).
- **[gatman45](https://github.com/gatman45/gshock)** — detailed report on the Casio health BLE protocol.
- **[Nikhil Kain](https://github.com/NikhilKain)** — [Stride](https://github.com/NikhilKain/stride), whose step dashboard inspired the Health screen's steps-to-go, rolling digits, yesterday / 7-day average, personal best, weekly goal, quick actions and awards (ideas only, no code copied).
- **[maxcodl](https://github.com/maxcodl)** — GBD-200 support, notifications, Time / Health / Profile redesign in this fork.

## License

MIT — see [LICENSE](LICENSE).

Tide constants: TICON-4, Hart-Davis et al. (2025), [doi:10.17882/109129](https://doi.org/10.17882/109129), CC BY 4.0. Home Assistant icon: Material Design Icons, Apache-2.0.
