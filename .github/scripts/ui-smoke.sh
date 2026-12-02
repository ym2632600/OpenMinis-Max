#!/usr/bin/env bash
# UI smoke: install the freshly built debug APK on the emulator, open the
# app's main surfaces (launcher + deep links), and capture screenshots for
# the ui-screenshots artifact. Never fails the build: screenshot capture is
# best-effort so a flaky emulator does not block the APK pipeline.
#
# Pass 1 (EN, glass off): home, chat, settings, appearance.
# Passes 2-4 (EN): subtle / standard / strong glass - home + chat each, plus
#   the appearance screen once (it shows the four-level glass row).
# Pass 5 (AR locale, strong glass): home, chat, appearance - RTL mirrored.
# Pass 6 (AR locale, glass off): home + chat - RTL with the plain theme.
# The level lives in appearance_prefs (AppearanceScreen KEY_GLASS_LEVEL);
# each pass seeds the pref while the app is stopped, then relaunches.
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

seed_glass() {  # $1 = off|subtle|standard|strong
  adb root || true
  sleep 2
  adb wait-for-device
  adb shell am force-stop "$PKG" || true
  cat > /tmp/appearance_prefs.xml <<PREFS
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="glass_level">$1</string>
    <int name="theme_mode" value="${2:-0}" />
    <int name="launch_session" value="3" />
</map>
PREFS
  adb push /tmp/appearance_prefs.xml "/data/data/$PKG/shared_prefs/appearance_prefs.xml" || true
}


scroll_down_small() {  # drag the content down ~20% of the screen, slowly (no fling), toward older messages
  SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
  W=${SIZE%x*}; H=${SIZE#*x}
  adb shell input swipe $((W / 2)) $((H * 4 / 10)) $((W / 2)) $((H * 6 / 10)) 900 || true
  sleep 2
}

scroll_up() {  # swipe the content up one screen
  SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
  W=${SIZE%x*}; H=${SIZE#*x}
  adb shell input swipe $((W / 2)) $((H * 8 / 10)) $((W / 2)) $((H * 2 / 10)) 400 || true
  sleep 2
}

tap_node() {  # $1 = text or content-desc substring to tap (best effort)
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || return 0
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
  XY=$(python3 - "$1" <<'PY'
import re, sys
needle = sys.argv[1]
xml = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n)
    d = re.search(r' content-desc="([^"]*)"', n)
    if needle in (t.group(1) if t else '') or needle in (d.group(1) if d else ''):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x1, y1, x2, y2 = map(int, b.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            break
PY
)
  [ -n "$XY" ] && adb shell input tap $XY || true
  sleep 2
}

# ── Pass 0: fresh-install default (no prefs file at all) ─────────────────────
# [GLASS-01] proves a new install starts on Standard glass, not the flat design.
adb root || true
sleep 2
adb wait-for-device
adb shell am force-stop "$PKG" || true
adb shell rm -f "/data/data/$PKG/shared_prefs/appearance_prefs.xml" || true
open_and_shot "" 00-home-fresh-default.png

# ── Pass 1: glass off, English ───────────────────────────────────────────────
seed_glass off
open_and_shot "" 01-home.png
open_and_shot "minis://action/new_chat" 02-chat.png
open_and_shot "minis://settings" 03-settings.png
open_and_shot "minis://settings/appearance" 04-appearance.png

# ── Passes 2-4: each glass level, English ────────────────────────────────────
for LEVEL in subtle standard strong; do
  seed_glass "$LEVEL"
  open_and_shot "" "05-home-glass-$LEVEL.png"
  open_and_shot "minis://action/new_chat" "06-chat-glass-$LEVEL.png"
done
seed_glass standard
open_and_shot "minis://settings/appearance" 07-appearance-glass-standard.png
scroll_up
shot 07b-appearance-glass-row.png

# D12: content UNDER the glass. Test data only, inside this disposable CI emulator
# (no provider, no network): 14 sessions so rows scroll under the capsule, and a
# 40-message chat so the chat list and composer have real content behind them.
adb shell am force-stop "$PKG" || true
adb pull "/data/data/$PKG/databases/minis.db" /tmp/rich-minis.db || true
adb pull "/data/data/$PKG/databases/minis.db-wal" /tmp/rich-minis.db-wal || true
python3 - <<'RICH'
import sqlite3, time, json
c = sqlite3.connect('/tmp/rich-minis.db')
now = int(time.time() * 1000)
cats = ['Code', 'Research', 'Writing', 'Travel']
for i in range(14):
    c.execute('INSERT OR REPLACE INTO sessions (id,title,model_id,created_at,updated_at,category,last_message,memory_enabled,edit_count) VALUES (?,?,?,?,?,?,?,1,0)',
        ('rich-sample-%d' % i, 'Sample %d: %s' % (i + 1, ['Android project', 'Weekly research', 'Travel checklist', 'Meeting notes'][i % 4]),
         'smoke-only', now - i * 60000, now - i * 60000, cats[i % 4], 'Emulator-only sample history'))
for i in range(40):
    role = 'user' if i % 2 == 0 else 'assistant'
    text = ('Sample question %d about the project layout and how the pieces fit together.' % (i // 2 + 1)) if role == 'user' else \
        ('Sample answer %d. This is emulator-only text so the list has real content to scroll under the glass bar and the composer. ' % (i // 2 + 1)) * 2
    if role == 'assistant' and i % 6 == 3:
        # High-contrast blocks (heading + dark code block) so the glass lens and blur are visible, not only thin text.
        text = '## Sample heading %d\n\n```\nsample code line one\nsample code line two\nsample code line three\n```\n\n' % i + text
    c.execute('INSERT OR REPLACE INTO messages (id,session_id,role,parts_json,created_at,sort_order,stream_interrupt_count,updated_at) VALUES (?,?,?,?,?,?,0,?)',
        ('rich-msg-%d' % i, 'rich-sample-0', role, json.dumps([{'type': 'text', 'value': text}]), now - (40 - i) * 1000, i, now))
c.commit()
c.execute('PRAGMA wal_checkpoint(TRUNCATE)')
c.close()
RICH
adb push /tmp/rich-minis.db "/data/data/$PKG/databases/minis.db" || true
adb shell rm -f "/data/data/$PKG/databases/minis.db-wal" "/data/data/$PKG/databases/minis.db-shm" || true
for LEVEL in subtle standard strong; do
  seed_glass "$LEVEL" 1
  open_and_shot "" "50-home-content-$LEVEL-light-en.png"
  scroll_up
  shot "51-home-content-scrolled-$LEVEL-light-en.png"
done
seed_glass strong 2
open_and_shot "" 52-home-content-strong-dark-en.png
scroll_up
shot 53-home-content-scrolled-strong-dark-en.png
# Open the 40-message chat by tapping its row, then scroll so text passes under the bars.
seed_glass strong 1
open_and_shot "" 54-home-before-open.png
tap_node "Sample 1: Android project"
sleep 5
shot 55-chat-content-strong-light-en.png
adb shell input swipe 500 700 500 300 300 || true
sleep 2
shot 56-chat-content-scrolled-strong-light-en.png
for STEP in b c d e f g; do
  scroll_down_small
  sleep 1
  shot "56-$STEP-chat-scrolled-steps-light.png"
done
seed_glass strong 2
open_and_shot "" 57-home-dark-before-open.png
tap_node "Sample 1: Android project"
sleep 5
adb shell input swipe 500 700 500 300 300 || true
sleep 2
shot 58-chat-content-scrolled-strong-dark-en.png
for STEP in b c d e f g; do
  scroll_down_small
  sleep 1
  shot "58-$STEP-chat-scrolled-steps-dark.png"
done
seed_glass standard

# S-coverage: every screen reachable by deep link, strong glass, light, English, at top and
# scrolled once. One frame per screen is the evidence for docs/GLASS_COVERAGE.md.
seed_glass strong 1
for ROUTE in settings settings/providers settings/model-groups settings/usage settings/skills settings/memory \
    settings/agents settings/scheduled settings/storage settings/mount-external settings/shared-folders \
    settings/logs settings/appearance settings/background settings/about settings/network settings/dns \
    settings/environments settings/rootfs; do
  NAME=$(echo "$ROUTE" | tr '/' '-')
  open_and_shot "minis://$ROUTE" "60-cov-$NAME.png"
  scroll_up
  shot "61-cov-$NAME-scrolled.png"
done
seed_glass standard

# D12: dark theme x every glass level, English (runs before the locale switch, so
# these are genuine English captures). theme_mode 2 = dark (same seed as pass 6).
for LEVEL in subtle standard strong; do
  seed_glass "$LEVEL" 2
  open_and_shot "" "40-home-glass-$LEVEL-dark-en.png"
  open_and_shot "minis://action/new_chat" "41-chat-glass-$LEVEL-dark-en.png"
done
# Light theme again for the steps below (they were captured in light).
seed_glass standard 1
open_and_shot "minis://action/new_chat" 42-chat-glass-standard-light-en-focus.png
tap_node "Message"
sleep 2
shot 43-chat-composer-focused-en.png
adb shell input keyevent 4 || true
seed_glass standard

# Quick jump sheet: shell menu, then the first item.
launch ""
sleep 8
tap_node "Shell"
shot 13-shell-menu.png
tap_node "Quick jump"
sleep 2
shot 14-quick-jump.png
adb shell input keyevent 4 || true
sleep 2
shot 14b-quick-jump-keyboard-hidden.png
adb shell input keyevent 4 || true

# ── Pass 5: strong glass, Arabic locale (RTL mirrored + values-ar) ───────────
adb root || true
if adb shell setprop persist.sys.locale ar-EG; then
  adb shell setprop ctl.restart zygote || true
  adb wait-for-device
  while [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != "1" ]; do sleep 2; done
  sleep 8
  seed_glass strong
  open_and_shot "" 08-home-arabic-glass-strong.png
  open_and_shot "minis://action/new_chat" 09-chat-arabic-glass-strong.png
  open_and_shot "minis://settings/appearance" 10-appearance-arabic-glass-strong.png
  scroll_up
  shot 10b-appearance-arabic-glass-row.png
  # A launcher intent alone keeps Appearance on top. Restart into home.
  adb shell am force-stop "$PKG" || true
  launch ""
  sleep 8
  tap_node "تنقّل سريع"
  shot 15-quick-jump-arabic.png
  adb shell input keyevent 4 || true
  adb shell input keyevent 4 || true

  # ── Pass 6: glass off, Arabic locale (plain RTL) ───────────────────────────
  seed_glass off
  open_and_shot "" 11-home-arabic.png
  open_and_shot "minis://action/new_chat" 12-chat-arabic.png
fi

# Large-font narrow-screen regression: landing text must grow, not clip.
adb shell settings put system font_scale 1.3 || true
adb shell am force-stop "$PKG" || true
open_and_shot "" 16-home-arabic-large-text.png
scroll_up
shot 16b-home-arabic-large-text-scrolled.png
adb shell settings put system font_scale 1.0 || true

# Dark-mode evidence for the same real landing and sheet, not a mockup.
seed_glass off 2
open_and_shot "" 17-home-arabic-dark.png
tap_node "تنقّل سريع"
shot 18-quick-jump-arabic-dark.png
adb shell input keyevent 4 || true
shot 18b-quick-jump-arabic-dark-keyboard-hidden.png

# Test data only, inside this disposable CI emulator. No provider or network.
# Populate real Room rows to inspect history and title search, not a UI mock.
adb shell am force-stop "$PKG" || true
adb pull "/data/data/$PKG/databases/minis.db" /tmp/smoke-minis.db || true
adb pull "/data/data/$PKG/databases/minis.db-wal" /tmp/smoke-minis.db-wal || true
python3 - <<'SAMPLE'
import sqlite3, time
c = sqlite3.connect('/tmp/smoke-minis.db')
now = int(time.time() * 1000)
for i, (title, category, preview) in enumerate([
    ('Sample: Android project', 'Code', 'Emulator-only sample history'),
    ('Sample: Weekly research', 'Research', 'A longer title and preview for layout review'),
    ('عينة: خطة المشروع', 'Writing', 'بيانات تجريبية داخل المحاكي فقط'),
    ('Sample: Travel checklist', 'Travel', 'No real bookings or messages'),
]):
    c.execute('INSERT OR REPLACE INTO sessions (id,title,model_id,created_at,updated_at,category,last_message,memory_enabled,edit_count) VALUES (?,?,?,?,?,?,?,1,0)',
        ('smoke-sample-' + str(i), title, 'smoke-only', now-i*1000, now-i*1000, category, preview))
c.commit()
c.execute('PRAGMA wal_checkpoint(TRUNCATE)')
c.close()
SAMPLE
adb push /tmp/smoke-minis.db "/data/data/$PKG/databases/minis.db" || true
adb shell rm -f "/data/data/$PKG/databases/minis.db-wal" "/data/data/$PKG/databases/minis.db-shm" || true
open_and_shot "" 19-sample-history-arabic-dark.png
tap_node "تنقّل سريع"
adb shell input text Sample || true
sleep 2
shot 20-sample-quick-jump-filter.png
adb shell input keyevent 4 || true
shot 20b-sample-quick-jump-filter-keyboard-hidden.png
adb shell input keyevent 4 || true
adb shell am force-stop "$PKG" || true
launch ""
sleep 8
tap_node "تنقّل سريع"
adb shell input text zzznotfound || true
sleep 2
shot 21-quick-jump-no-results.png
tap_node "مسح"
shot 22-quick-jump-cleared.png

ls -la shots/

# Glass over sample history on the main surfaces, light and dark. The app
# locale stays Arabic after the locale passes above (the emulator did not
# switch back reliably), so labels are Arabic and no English glass claim is made.
# Sample rows are already in the disposable emulator DB (test data only).
glass_surfaces() {  # $1 = suffix, $2 = theme_mode
  seed_glass strong "$2"
  open_and_shot "" "30-home-sample-glass-$1.png"
  tap_node "تنقّل سريع"
  shot "31-quick-jump-sample-glass-$1.png"
  adb shell input text Sample || true
  sleep 2
  adb shell input keyevent 111 || true
  sleep 1
  shot "32-quick-jump-filter-glass-$1.png"
  adb shell am force-stop "$PKG" || true
  seed_glass strong "$2"
  open_and_shot "minis://settings" "33-settings-glass-$1.png"
  open_and_shot "minis://action/new_chat" "35-chat-glass-$1.png"
}
glass_surfaces arabic-light 1
glass_surfaces arabic-dark 2
