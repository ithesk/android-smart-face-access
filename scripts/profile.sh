#!/bin/sh
set -eu
adb -d get-state
for prop in ro.product.marketname ro.product.model ro.build.version.release ro.build.version.sdk ro.product.cpu.abilist ro.soc.model ro.board.platform ro.boot.verifiedbootstate; do printf '%s: ' "$prop"; adb -d shell getprop "$prop"; done
adb -d shell cat /sys/devices/system/cpu/present
adb -d shell cat /proc/meminfo
adb -d shell dumpsys battery
adb -d shell dumpsys media.camera
adb -d shell dumpsys thermalservice
