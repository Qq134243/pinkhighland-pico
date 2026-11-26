#!/bin/zsh
# 开发用：点击 App 里某个文字的按钮，然后截一张空间截图。用法：tools/ui.sh "按钮文字" <截图名>
export PICO_HOME="$HOME/Library/PICO/sdk"; P=~/.npm-global/bin/pico-cli
[ -n "$1" ] && $P interact act --package com.pinkhighland.manor --text "$1" --action click --format json 2>&1 | head -c 300; echo
sleep ${WAIT:-4}
[ -n "$2" ] && $P capture screenshot --spatial --size 1920x1080 --out ~/pinkhighland-pico/tools/shots/$2.png 2>&1 | tail -1
