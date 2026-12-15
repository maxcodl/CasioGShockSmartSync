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

All GBD-200 versions share the same inside (Casio module 3506), so they should all work the same:

| Model | Released |
|:--|:--|
| GBD-200-1, GBD-200-2, GBD-200-9 | 2021 |
| GBD-200RD-4, GBD-200RD-4CG | 2021 |
| GBD-200SM-1A5, GBD-200SM-1A6 | 2021 |
| GBD-200UU-1, GBD-200UU-9 | 2022 |
| GBD-200LM-1 | 2023 |
| GBD-200-FC (FC Tokyo) | 2023 |
| GBD-200-1A1, GBD-200-7 | 2025 |

No other watch uses module 3506 (list from [shockbase](https://shockbase.org/watches/modules_dyn.php?module=3506)).
The GBD-100 (module 3481) and GBD-300 (module 3568) look alike but are different inside: the GBD-200 work here
(steps, goals, interval timer, ride fixes) is not tested on them.
Other models may work through the upstream app, but are not tested here.

## Features

**Time**
- One-tap time sync, auto timezone when you travel
- World clocks you can add and remove, 12h / 24h
- Calendar events sent to the watch as reminders
- Weather card with the next 12 hours (Open-Meteo, no account)

**Health**
- Steps, distance, energy and a 7-day goal streak
- Week and month history, stored on the phone
- Step goal, height and weight read from and saved to the watch
- Remove false steps (an auto or bus ride) per hour or day; optional ride finder suggests how many
- Goals on the watch: daily calories and distance, monthly distance and time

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
- Display, sound, light and power saving from the phone
- Alarms read from the watch (the GBD-200 does not take alarms from a phone)
- Interval timer: step lengths, repeats and names
- No Casio ID, no account, no tracking

## Install

Download the APK from [Releases](https://github.com/maxcodl/CasioGShockSmartSync/releases) and install it on your phone.

## Credits

- **[izivkov](https://github.com/izivkov)** — author of [G-Shock Smart Sync](https://github.com/izivkov/CasioGShockSmartSync) and the [GShockAPI](https://github.com/izivkov/GShockAPI) library this fork is built on.
- **[ExcuseMi](https://github.com/ExcuseMi/CasioGShockSmartSync)** — DW-H5600 health support, UI work, the plugin system and [smartsync-plugins](https://github.com/ExcuseMi/smartsync-plugins).
- **[gatman45](https://github.com/gatman45/gshock)** — detailed report on the Casio health BLE protocol.
- **[Nikhil Kain](https://github.com/NikhilKain)** — [Stride](https://github.com/NikhilKain/stride), whose step dashboard inspired the Health screen's steps-to-go, rolling digits, yesterday / 7-day average, personal best, weekly goal, quick actions and awards (ideas only, no code copied).
- **[me ;p](https://github.com/maxcodl)** — GBD-200 support, notifications, Time / Health / Profile redesign in this fork.

## License

MIT — see [LICENSE](LICENSE).

Tide constants: TICON-4, Hart-Davis et al. (2025), [doi:10.17882/109129](https://doi.org/10.17882/109129), CC BY 4.0. Home Assistant icon: Material Design Icons, Apache-2.0.
