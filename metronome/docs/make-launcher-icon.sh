#!/bin/bash
convert -size 800x800 xc:none \
  -fill '#139E80' -draw 'roundrectangle 0,0 799,799 176,176' \
  -fill white -draw 'polygon 184,712 616,712 504,168 296,168' \
  -stroke '#139E80' -strokewidth 56 -draw 'line 400,640 490,168' \
  -stroke white -strokewidth 56 -draw 'line 490,168 516,40' \
  -stroke none -fill white -draw 'roundrectangle 152,696 648,752 28,28' \
  -filter Lanczos -resize "$1x$1" "$2"
