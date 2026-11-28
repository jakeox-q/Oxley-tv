# What was changed on the TV

TV: FFalcon (TCL) Android TV 11, device `C06`, firmware V8-T221T05-LF1V355, 32-bit, ~940 MB RAM.
Network: 192.168.1.2 (Wi-Fi MAC 04:f4:d8:8b:2d:19). Applied 28 Nov 2026.

## Home screen
- Installed the [tv-detox](https://github.com/ansub/tv-detox) home screen (`com.ansub.tvhome`), with Netflix,
  YouTube and Prime Video pinned.
- Turned off Google's stock home screen (`com.google.android.tvlauncher`): ~117 MB RAM → the new one uses ~20 MB.

## Oxley TV app
- Installed `au.oxley.tv` (built from `app/`), the retro cartoon channel app.
- Home screen apps: BackWhen TV, Oxley TV, Netflix, YouTube, Prime Video.

## BackWhen TV
- Sideloaded [BackWhen TV](https://www.backwhentv.com/) 1.96 (`stream.backwhen`) from backwhentv.com/get.
  Retro 90s cable TV with a channel guide. It updates itself (OK-hold in the guide when it says UPDATE READY).
  Remove with `adb uninstall stream.backwhen`.

## Turned off (not deleted)
| App | Package |
| --- | --- |
| Rakuten TV | `tv.wuaki.apptv` |
| Google Play Movies | `com.google.android.videos` |
| Google Play Games | `com.google.android.play.games` |
| YouTube Music | `com.google.android.youtube.tvmusic` |
| Red Bull TV | `com.nousguide.android.rbtv` |
| Twitch | `tv.twitch.android.app` |
| Stan | `au.com.stan.and` |
| Disney+ | `com.disney.disneyplus` |
| Google recommendations feed (ad rows) | `com.google.android.tvrecommendations` |
| TCL pop-up messages | `com.tcl.messagebox` |
| TCL stickers | `com.tcl.esticker` |
| TCL content feed | `com.tcl.waterfall.overseas` |
| TCL Alexa | `com.tcl.smartalexa` |

All of these are listed on the TV in `/data/local/tmp/tvhome-disabled.txt`.

## Undo
Turn USB debugging back on if it's off, then from tv-detox:

    sh undo.sh 192.168.1.2

Or turn one app back on:

    adb connect 192.168.1.2:5555
    adb shell pm enable <package>

## Left on deliberately
Remote/Bluetooth (`com.tcl.tcl_bt_rcu_service`, `com.tcl.autopair`), HDMI/tuner (`com.tcl.tv`, `com.tcl.tvinput`),
voice search (`com.google.android.katniss`, `com.tcl.micmanager`), TCL settings/system/setup/user agreement,
Chromecast (`com.google.android.apps.mediashell`), Google Play and Play services, USB media players.
