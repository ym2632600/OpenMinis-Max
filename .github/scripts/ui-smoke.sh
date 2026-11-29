#!/usr/bin/env bash
# UI smoke: install the freshly built debug APK on the emulator, open the
# app's main surfaces (launcher + deep links), and capture screenshots for
# the ui-screenshots artifact. Never fails the build: screenshot capture is
# best-effort so a flaky emulator does not block the APK pipeline.
#
# Pass 1 (EN, default theme): home, chat, voice-chat, settings.
# Pass 2 (EN, Glass on): home, chat, settings - the C16 glass bars are a
#   settings toggle, so the pass seeds appearance_prefs before relaunching.
# Pass 3 (AR locale, Glass on): the same three screens, RTL + values-ar.
set -uxo pipefail

mkdir -p shots
APK=$(ls apk/*.apk | head -1)
# 1.17 moved the app to com.openminis.max so it installs alongside upstream;
# launching by the old id silently captured the home screen instead.
PKG=com.openminis.max

adb wait-for-device
while [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != "1" ]; do sleep 2; done
sleep 5

adb install -r "$APK"

shot() {
  adb shell screencap -p /sdcard/shot.png || return 0
  adb pull /sdcard/shot.png "shots/$1" || return 0
}

launch() {  # $1 = minis:// deep link, empty = plain launcher start
  if [ -n "$1" ]; then
    adb shell am start -a android.intent.action.VIEW -d "$1" "$PKG" || true
  else
    adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null || true
  fi
}

open_and_shot() {  # $1 = deep link or "", $2 = filename
  launch "$1"
  sleep 10
  shot "$2"
}

# ── Pass 1: default theme, English ───────────────────────────────────────────
open_and_shot "" 01-home.png
open_and_shot "minis://action/new_chat" 02-chat.png
open_and_shot "minis://action/voice_chat" 03-voice.png
open_and_shot "minis://settings" 04-settings.png

# ── Pass 2: Glass on, English ────────────────────────────────────────────────
# The Glass toggle lives in plain appearance prefs (AppearanceScreen
# KEY_GLASS_EFFECT); seed it while the app is stopped, then relaunch.
adb root || true
sleep 2
adb wait-for-device
adb shell am force-stop "$PKG" || true
cat > /tmp/appearance_prefs.xml <<'PREFS'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="glass_effect" value="true" />
</map>
PREFS
adb push /tmp/appearance_prefs.xml "/data/data/$PKG/shared_prefs/appearance_prefs.xml" || true

open_and_shot "" 05-home-glass.png
# Diagnostics for the home setup-card subtitle clipping (1.21 investigation):
# a settled re-shot rules out capture/animation artifacts, the uiautomator
# dump gives the subtitle node's exact layout bounds, and font_scale rules
# out a system-level scale surprise.
sleep 8
shot 05b-home-glass-settled.png
adb shell settings get system font_scale > shots/05c-font-scale.txt || true
adb exec-out uiautomator dump /dev/tty > shots/05d-ui-dump.xml 2>/dev/null || adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml shots/05d-ui-dump.xml || true
open_and_shot "minis://action/new_chat" 06-chat-glass.png
open_and_shot "minis://settings" 07-settings-glass.png

# ── Pass 3: Glass on, Arabic locale (RTL + values-ar) ────────────────────────
adb root || true
if adb shell setprop persist.sys.locale ar-EG; then
  adb shell setprop ctl.restart zygote || true
  adb wait-for-device
  while [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != "1" ]; do sleep 2; done
  sleep 8
  open_and_shot "" 08-home-arabic-glass.png
  open_and_shot "minis://action/new_chat" 09-chat-arabic-glass.png
  open_and_shot "minis://settings" 10-settings-arabic-glass.png
fi

ls -la shots/
