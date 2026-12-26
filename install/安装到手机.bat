@echo off
chcp 65001 >nul
cd /d "%~dp0"
where adb >nul 2>nul || if not exist adb.exe (echo 没有找到 adb。请把安卓官方 platform-tools 里的文件放到这个文件夹。& pause & exit /b 1)
if not exist gongren-solo.apk (echo 没有找到 gongren-solo.apk，请放到这个文件夹。& pause & exit /b 1)
echo 请确认：这是备用手机，已恢复出厂设置，没有登录任何账号，并打开了 USB 调试。
pause
adb wait-for-device
adb install -r gongren-solo.apk || (echo 安装失败，请看上面的提示。& pause & exit /b 1)
adb shell dpm set-device-owner com.gongren.solo/com.gongren.child.AdminReceiver || (echo 设置失败。多半是手机里还有账号，请删除账号后重试。& pause & exit /b 1)
adb shell am start -n com.gongren.solo/com.gongren.child.MainActivity
echo 完成。请在手机上设置家长密码，设好后立即开始管理。
pause
