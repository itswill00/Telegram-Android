#!/usr/bin/env bash
# Regenerates legacy launcher PNGs from the MCGram SVG sources.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/tools/branding"
RES="$ROOT/TMessagesProj_App/src/main/res"
for spec in mdpi:48 hdpi:72 xhdpi:96 xxhdpi:144 xxxhdpi:192; do
    density="${spec%%:*}"
    size="${spec##*:}"
    out="$RES/mipmap-$density"
    mkdir -p "$out"
    rsvg-convert -w "$size" -h "$size" "$SRC/mcgram-icon-square.svg" -o "$out/ic_launcher.png"
    rsvg-convert -w "$size" -h "$size" "$SRC/mcgram-icon-round.svg" -o "$out/ic_launcher_round.png"
done
echo "MCGram legacy launcher icons regenerated."
