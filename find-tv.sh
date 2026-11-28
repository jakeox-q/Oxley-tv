#!/usr/bin/env bash
# Find the FFalcon TV on the local network and dump a read-only report via ADB.
# Run this on a laptop connected to the same Wi-Fi as the TV.
# Nothing on the TV is changed.
#
# Before running: on the TV, Settings > Device Preferences > About,
# click "Android TV OS Build" 7 times, then Developer options > USB debugging ON.
#
# Usage:  ./find-tv.sh            (auto-find by MAC address)
#         ./find-tv.sh 192.168.1.23   (skip the search, use this IP)

set -u

# MAC addresses from the TV's Product information screen
WIFI_MAC="04:f4:d8:8b:2d:19"
WIRED_MAC="48:87:b8:c2:69:a2"
REPORT="tv-report.txt"

command -v adb >/dev/null 2>&1 || {
  echo "adb not found. Install it first:"
  echo "  macOS:   brew install android-platform-tools"
  echo "  Windows: winget install Google.PlatformTools"
  echo "  Linux:   sudo apt install adb"
  exit 1
}

# Normalise a MAC so macOS's "4:f4:d8:..." matches "04:f4:d8:..."
norm_mac() { echo "$1" | tr 'A-F' 'a-f' | awk -F'[:-]' '{for(i=1;i<=NF;i++) printf "%s%02s", (i>1?":":""), $i; print ""}' | sed 's/ /0/g'; }

find_ip() {
  local os base my_ip
  os="$(uname)"
  if [ "$os" = "Darwin" ]; then
    my_ip="$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null)"
  else
    my_ip="$(ip -4 route get 1.1.1.1 2>/dev/null | awk '{for(i=1;i<=NF;i++) if($i=="src") print $(i+1)}')"
  fi
  [ -z "$my_ip" ] && { echo "Couldn't work out this laptop's IP." >&2; return 1; }
  base="${my_ip%.*}"
  echo "Scanning ${base}.0/24 (this laptop is $my_ip)..." >&2

  for i in $(seq 1 254); do
    if [ "$os" = "Darwin" ]; then ping -c 1 -t 1 "$base.$i" >/dev/null 2>&1 &
    else ping -c 1 -W 1 "$base.$i" >/dev/null 2>&1 &
    fi
  done
  wait

  local want1 want2 line ip mac
  want1="$(norm_mac "$WIFI_MAC")"; want2="$(norm_mac "$WIRED_MAC")"
  while read -r line; do
    ip="$(echo "$line" | grep -oE '([0-9]{1,3}\.){3}[0-9]{1,3}' | head -1)"
    mac="$(echo "$line" | grep -oiE '([0-9a-f]{1,2}[:-]){5}[0-9a-f]{1,2}' | head -1)"
    [ -z "$mac" ] && continue
    mac="$(norm_mac "$mac")"
    if [ "$mac" = "$want1" ] || [ "$mac" = "$want2" ]; then echo "$ip"; return 0; fi
  done < <(arp -a 2>/dev/null)
  return 1
}

TV_IP="${1:-}"
if [ -z "$TV_IP" ]; then
  TV_IP="$(find_ip)" || {
    echo "TV not found. Check it's on and on the same network, or look up its IP in the"
    echo "Netgear app / routerlogin.net (attached devices) and run: ./find-tv.sh <IP>"
    exit 1
  }
fi
echo "TV found at $TV_IP"

adb connect "$TV_IP:5555"
echo "If the TV shows 'Allow debugging?', tick 'Always allow' and press OK. Waiting..."
for _ in $(seq 1 30); do
  adb -s "$TV_IP:5555" get-state 2>/dev/null | grep -q device && break
  sleep 1
done
adb -s "$TV_IP:5555" get-state 2>/dev/null | grep -q device || {
  echo "Couldn't connect. Make sure USB debugging is ON in Developer options, then re-run."
  exit 1
}

S="adb -s $TV_IP:5555 shell"
{
  echo "=== Device ==="
  for p in ro.product.manufacturer ro.product.model ro.product.device ro.build.version.release \
           ro.build.fingerprint ro.product.cpu.abi; do
    echo "$p = $($S getprop $p | tr -d '\r')"
  done
  echo; echo "=== Memory ==="; $S cat /proc/meminfo | head -3
  echo; echo "=== Storage ==="; $S df -h /data | tail -1
  echo; echo "=== Current home screen ==="
  $S cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1
  echo; echo "=== Third-party apps ==="; $S pm list packages -3 | sort
  echo; echo "=== System apps ==="; $S pm list packages -s | sort
  echo; echo "=== Already disabled ==="; $S pm list packages -d | sort
} | tr -d '\r' > "$REPORT"

echo "Done. Report saved to $REPORT — paste it back to Claude for a tailored clean-up list."
