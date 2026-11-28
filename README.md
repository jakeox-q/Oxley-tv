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

## Oxley TV app: retro cartoon channels

`app/` is a tiny Android TV app (25 KB, no Gradle) that plays public-domain cartoons like live TV:

- **6 channels:** 1 Saturday Morning (everything mixed), 2 Popeye, 3 Looney Tunes, 4 Superman, 5 Betty Boop,
  6 Toon Town (Casper, Felix, Woody Woodpecker, Mighty Mouse and friends). 114 cartoons, streamed from the
  Internet Archive.
- **No skipping:** what's on depends only on the clock, so turning it on lands you mid-show. Pause, rewind and
  fast-forward just show what's on.
- **Remote:** up/down or CH+/CH− changes channel, OK shows Now/Next, number keys jump to a channel, Back exits.
- A cartoon that won't play is dropped from the lineup ("Technical difficulties, please stand by").

### Change the channels

1. Edit `tools/channels.src.json` (add or remove Internet Archive items, or add channels).
2. Run `python3 tools/make_channels.py`. It looks up each cartoon's file and length and writes `channels.json`.
3. Commit and push. The TV picks up the new `channels.json` from GitHub the next time the app opens.
   No reinstall needed.

Looney Tunes plays every original public-domain short as first released, including ones with racist caricatures
and wartime propaganda of their time. Later colorized and redrawn versions are skipped.

**Your own files:** add an entry like `{"url": "http://192.168.1.4:8000/ducktales-01.mp4", "title": "DuckTales",
"dur": 1320}` to a channel's `sources`. The URL can be any MP4 on a computer at home that stays on
(for example `python3 -m http.server 8000` in a folder of videos). `dur` is the length in seconds.

### Build and install

```sh
sh app/build.sh                               # needs Java 17 + Android SDK 34 (see the top of build.sh)
adb connect 192.168.1.2:5555
adb install -r app/out/oxley-tv.apk
```

`app/key.jks` (the signing key) is made on the first build and is not in git. Keep a copy: updates must be
signed with the same key, or the app has to be uninstalled first.

Art: `python3 tools/make_art.py` redraws the launcher tile and icon.

## Other kids / retro options

- Free: Pluto TV or Samsung TV Plus (cartoon channels that play like live TV, no skipping, with ads).
- Your own media library: run ErsatzTV or Tunarr on a PC/NAS to make scheduled channels, and watch them through
  Jellyfin, Plex or TiviMate on the TV.
