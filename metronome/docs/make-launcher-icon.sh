#!/bin/bash
# Draws the launcher icon. Usage: make-launcher-icon.sh 40 resources/drawables/launcher_icon.png
# Layers: green square, white rod, white body, green rod clipped to the body, base.
T=$(mktemp -d)
convert -size 800x800 xc:none -fill white -draw 'polygon 184,712 616,712 504,168 296,168' $T/body.png
convert -size 800x800 xc:none -stroke '#139E80' -strokewidth 68 -draw 'line 360,640 730,270' $T/rod.png
convert $T/rod.png $T/body.png -compose DstIn -composite $T/rodin.png
convert -size 800x800 xc:none \
  -fill '#139E80' -draw 'roundrectangle 0,0 799,799 176,176' \
  -stroke white -strokewidth 68 -draw 'line 360,640 730,270' \
  $T/body.png -composite $T/rodin.png -composite \
  -stroke none -fill white -draw 'roundrectangle 152,696 648,752 28,28' \
  -filter Lanczos -resize "$1x$1" "$2"
rm -rf $T
