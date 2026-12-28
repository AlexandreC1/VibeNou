#!/bin/bash
cd "${RUNNER_TEMP:-/tmp}"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_AVD_HOME="$HOME/.android/avd"
alive() { pgrep -f qemu-system > /dev/null; }
booted() { [ "$(timeout 5 adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ]; }

start() {
  adb kill-server > /dev/null 2>&1
  gpu="${1:-swangle_indirect}"
  echo "graphics: $gpu"
  (emulator -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu "$gpu" -memory 4096; echo "the emulator ended with code $?") > emulator.log 2>&1 &
  disown
  for i in $(seq 1 60); do
    booted && break
    if ! alive && [ "$i" -gt 3 ]; then break; fi
    sleep 5
  done
  tail -20 emulator.log
  booted || return 1
  sleep 15
}

case "$1" in
  start) start "$2" ;;
  alive) alive && booted ;;
  why)
    alive && echo "the phone is still running" || echo "the phone has shut down"
    tail -30 emulator.log
    free -m
    sudo dmesg | tail -15
    ;;
esac
