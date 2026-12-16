#!/bin/bash
# 一键跑一次识别回归：重装 -> 重绑无障碍 -> 打开指定测试页 -> 点球 -> 截图 + 抓日志
# 用法: ./run_case.sh p3_pdd.html shot_name [tapX tapY]
export MSYS_NO_PATHCONV=1
ADB=~/AppData/Local/Android/Sdk/platform-tools/adb.exe
ROOT="C:/Users/52752/WorkBuddySpaces/拾光账本"
PAGE=${1:-p3_pdd.html}
NAME=${2:-shot}
TX=${3:-1072}
TY=${4:-1008}

cd "$ROOT" || exit 1
$ADB install -r app/build/outputs/apk/debug/shiguang-v*-debug.apk >/dev/null 2>&1
# 顺序很重要：必须先让 app 跑起来，再写无障碍设置。
# 被 force-stop 过的包处于 stopped 状态，系统不会给它绑定无障碍。
$ADB shell 'settings put secure enabled_accessibility_services null'
$ADB shell 'settings put secure accessibility_enabled 0'
$ADB shell am start -n com.shiguang.ledger/.MainActivity >/dev/null 2>&1
sleep 3
$ADB shell 'settings put secure enabled_accessibility_services com.shiguang.ledger/com.shiguang.ledger.service.LedgerAccessibilityService'
$ADB shell 'settings put secure accessibility_enabled 1'
sleep 3
echo "--- bound ---"
$ADB shell dumpsys accessibility | grep -a "Bound services" | head -1
$ADB logcat -c
$ADB shell am start -n com.android.chrome/com.google.android.apps.chrome.Main -d "http://10.0.2.2:8899/$PAGE" >/dev/null 2>&1
sleep 5
$ADB shell input tap "$TX" "$TY"
sleep 10
$ADB exec-out screencap -p > "_shots/$NAME.png"
$ADB logcat -d | grep -a "QuickOCR" | head -3
echo "--- focus ---"
$ADB shell dumpsys window | grep -a mCurrentFocus | head -1
