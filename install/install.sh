#!/bin/sh
# Mac / Linux：把 gongren-solo.apk 放在同一文件夹后运行 sh install.sh
cd "$(dirname "$0")" || exit 1
echo "请确认：备用手机，已恢复出厂设置，没有登录账号，已打开 USB 调试。按回车继续。"; read -r _
adb wait-for-device
adb install -r gongren-solo.apk || exit 1
adb shell dpm set-device-owner com.gongren.solo/com.gongren.child.AdminReceiver || { echo "设置失败，多半是手机里还有账号。"; exit 1; }
adb shell am start -n com.gongren.solo/com.gongren.child.MainActivity
echo "完成。请在手机上设置家长密码。"
