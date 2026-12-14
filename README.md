**Status**: 🔴 POC | **Mode**: 🤖 Claude Code | **Updated**: 2026-12-14

# Garmin Apps

Custom watch faces and apps for Garmin smartwatches, built with the [Connect IQ](https://developer.garmin.com/connect-iq/sdk/) platform and Monkey C.

## Apps

| App | What it is | Where it lives |
|-----|------------|----------------|
| Metronome | Phone and watch metronome | Moved to its own repo: <https://github.com/k1monfared/metronome>, web page: <https://k1monfared.com/metronome/> |
| Analog Watch Face | Simple, elegant watch face with hands | Planned |
| Lap Counter | One button counter for laps, reps, etc. | Planned |
| Motion Logger | Record accelerometer and GPS data for swim stroke analysis | Planned |

## Motivation

Write personal watch faces and utility apps that can be sideloaded directly onto a Garmin watch, without depending on the Connect IQ Store ecosystem.

## Platform notes

- **Language:** Monkey C
- **SDK:** Free Connect IQ SDK with the VS Code extension
- **Sideloading:** a build produces a `.prg` file that is copied to `GARMIN/APPS/` on the watch over USB
- **Signing:** apps are signed with a self generated RSA 4096 bit key
- **Limitation:** sideloaded apps cannot use Connect IQ app settings, those need the Store

## License

GNU General Public License, version 3. See `LICENSE`.
