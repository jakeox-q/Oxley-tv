# Oxley TV

Clean-up and custom apps for the FFalcon (TCL) Android TV 11 set.

## Why not reflash?

There is no custom ROM for FFalcon/TCL TV boards. The bootloader is locked, and flashing firmware not built
for this exact board can brick the TV. Keep it on official firmware (V8-T221T05-LF1V355 or later). Then clean it
up over ADB: turn off the bloat apps and swap the home screen.

## Steps

1. TV: Settings → Device Preferences → About → click **Android TV OS Build** 7×.
   Then Developer options → **USB debugging** ON.
2. Laptop on the same Wi-Fi: `./find-tv.sh` finds the TV by MAC address, connects with ADB and writes
   `tv-report.txt` (read-only).
3. Clean-up: use [tv-detox](https://github.com/ansub/tv-detox) (`candidates.sh` first, which only reads; `undo.sh`
   reverses it). Or install **Projectivy Launcher** from the Play Store and turn off the TCL apps from the report.

## Kids / retro channels

- Free: Pluto TV or Samsung TV Plus (cartoon channels that play like live TV, no skipping, with ads).
- Your own: run ErsatzTV or Tunarr on a PC/NAS to make scheduled channels from your media, and watch them through
  Jellyfin, Plex or TiviMate on the TV.
