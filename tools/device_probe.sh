#!/usr/bin/env bash
# IMA device probe: collects real hardware/software facts from a connected
# Android device over adb. No root required. Run from the project root with the
# Redmi Note 7 Pro connected and USB debugging enabled:
#   bash tools/device_probe.sh > device_probe.txt
set -u
ADB="${ADB:-adb}"
if ! "$ADB" get-state >/dev/null 2>&1; then
  echo "No adb device. Connect the phone, enable USB debugging and authorize this computer." >&2
  exit 1
fi
sh() { "$ADB" shell "$@" 2>/dev/null | tr -d '\r'; }
echo "=== identity"
echo "model: $(sh getprop ro.product.model)"
echo "manufacturer: $(sh getprop ro.product.manufacturer)"
echo "android: $(sh getprop ro.build.version.release) (API $(sh getprop ro.build.version.sdk))"
echo "build: $(sh getprop ro.build.display.id)"
echo "abi: $(sh getprop ro.product.cpu.abi) / $(sh getprop ro.product.cpu.abilist)"
echo "soc: $(sh getprop ro.board.platform) / $(sh getprop ro.soc.model)"
echo "security patch: $(sh getprop ro.build.version.security_patch)"
echo
echo "=== cpu topology (/sys/devices/system/cpu)"
for d in $(sh 'ls -d /sys/devices/system/cpu/cpu[0-9]*'); do
  id="${d##*cpu}"
  online=$(sh "cat $d/online 2>/dev/null || echo 1")
  maxf=$(sh "cat $d/cpufreq/cpuinfo_max_freq 2>/dev/null || cat $d/cpufreq/scaling_max_freq 2>/dev/null || echo 0")
  cap=$(sh "cat $d/cpu_capacity 2>/dev/null || echo 0")
  clu=$(sh "cat $d/topology/cluster_id 2>/dev/null || cat $d/topology/physical_package_id 2>/dev/null || echo -1")
  echo "cpu$id online=$online maxfreq_khz=$maxf capacity=$cap cluster=$clu"
done
echo
echo "=== memory"
sh 'grep -E "MemTotal|MemAvailable|SwapTotal" /proc/meminfo'
echo
echo "=== thermal zones"
sh 'for z in /sys/class/thermal/thermal_zone*; do echo "$(cat $z/type 2>/dev/null) $(cat $z/temp 2>/dev/null)"; done' | head -30
echo
echo "=== gpu / compute loaders"
sh 'dumpsys SurfaceFlinger 2>/dev/null | grep -iE "GLES|renderer|vendor" | head -6'
sh 'ls /system/lib64/libOpenCL* /vendor/lib64/libOpenCL* /system/lib64/libvulkan* /vendor/lib64/libvulkan* 2>/dev/null'
sh 'ls /vendor/lib64/egl /system/lib64/egl 2>/dev/null | head -20'
echo
echo "=== storage"
sh 'df -h /data /storage/emulated/0 2>/dev/null'
sh 'sm list-volumes 2>/dev/null'
echo
echo "=== ima app (if installed)"
sh 'pm list packages | grep com.iqmax.ima'
sh 'dumpsys package com.iqmax.ima | grep -E "versionName|targetSdk|minSdk" | head -5'
