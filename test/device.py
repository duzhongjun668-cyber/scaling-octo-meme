"""在虚拟手机上走一遍：设置、接管、拦截、学习、到时、重启、密码卸载。"""
import re, subprocess, sys, time
PKG, MAIN = "com.gongren.solo", "com.gongren.solo/com.gongren.child.MainActivity"
log = []


def sh(c, t=60):
    return subprocess.run(["adb", "shell", c], capture_output=True, text=True, timeout=t).stdout.strip()


def ui():
    for _ in range(4):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml")
        x = sh("cat /sdcard/u.xml")
        if "<node" in x: return x
        time.sleep(1)
    return ""


def nodes(): return [(m[1], m[2], [int(v) for v in re.findall(r"\d+", m[3])]) for m in re.finditer(r'text="([^"]*)".*?class="([^"]*)".*?bounds="([^"]*)"', ui())]


def tap(text, scroll=6):
    for _ in range(scroll):
        for t, c, b in sorted(nodes(), key=lambda n: (n[0] != text, not n[1].endswith("Button"))):
            if text in t and b[3] - b[1] > 30:
                sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1.2); return True
        sh("input swipe 500 1300 500 700 300"); time.sleep(.8)
    note(f"找不到按钮：{text}", False); return False


def fill(i, v, dialog=False):
    e = [b for t, c, b in nodes() if c.endswith("EditText")]
    if len(e) <= i: note(f"找不到输入框 {i}", False); return
    b = e[i]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(.6); sh(f"input text {v}"); time.sleep(.4); (None if dialog else sh("input keyevent 111")); time.sleep(.6)


def top():
    m = re.search(r"topResumedActivity=.*? (\S+)/", sh("dumpsys activity activities | grep topResumedActivity"))
    return m[1] if m else "?"


def note(name, ok):
    log.append(("通过 " if ok else "失败 ") + name); print(log[-1], flush=True)
    if not ok and sum(x.startswith("画面") for x in log) < 4: log.append("画面 " + top() + "：" + " | ".join(t for t, c, b in nodes() if t)[:260])
def has(t): return t in ui()


def launch(p): sh(f"monkey -p {p} -c android.intent.category.LAUNCHER 1"); time.sleep(3)


def blocked(name, cmd):
    sh(cmd); time.sleep(3); t = top(); note(f"{name} 被挡回（现在是 {t}）", t == PKG)


def main():
    sh("settings put global hide_error_dialogs 1"); time.sleep(40)  # 等虚拟手机稳定
    if has("Close app"): tap("Close app")
    subprocess.run(["adb", "install", "-r", "gongren-solo.apk"], check=True)
    sh(f"am start -n {MAIN}"); time.sleep(4)
    tap("开始设置"); fill(0, "246810"); fill(1, "246810"); tap("保存"); note("进入设置向导", has("公韧亲子 管理"))
    # 这几个开关在真手机上由家长手动打开，这里用命令代替
    sh(f"pm grant {PKG} android.permission.CALL_PHONE")
    sh(f"dpm set-active-admin {PKG}/com.gongren.child.AdminReceiver")
    sh(f"cmd role add-role-holder android.app.role.HOME {PKG}")
    sh(f"settings put secure enabled_accessibility_services {PKG}/com.gongren.child.Guard; settings put secure accessibility_enabled 1"); time.sleep(3)
    sh("input keyevent 3"); time.sleep(3)
    log.append("开关 " + sh("settings get secure enabled_accessibility_services") + " " + sh("wm size"))
    tap("开始管理", 12); note("管理生效后回到首页", has("申请用手机") and not has("没有全部打开"))
    settings, chrome = "am start -a android.settings.SETTINGS", "monkey -p com.android.chrome -c android.intent.category.LAUNCHER 1"
    blocked("系统设置", settings); blocked("浏览器", chrome)
    blocked("最近任务", "input keyevent 187"); sh("input keyevent 3"); time.sleep(2)
    r = subprocess.run(["adb", "uninstall", PKG], capture_output=True, text=True); note("不能直接卸载", "Success" not in r.stdout)
    # 输错和输对密码
    tap("申请用手机"); tap("年级练习"); tap("查资料"); tap("请家长输入密码"); fill(0, "111111"); tap("同意，开始学习"); note("密码错误进不去", not has("还可以学习"))
    fill(0, "246810"); tap("同意，开始学习"); note("密码正确进入学习", has("还可以学习"))
    tap("年级练习"); note("能做练习", has("提交答案")); blocked("学习时打开浏览器", chrome)
    # 重启
    subprocess.run(["adb", "reboot"]); subprocess.run(["adb", "wait-for-device"], timeout=240)
    for _ in range(90):
        if sh("getprop sys.boot_completed") == "1": break
        time.sleep(2)
    time.sleep(25); sh("wm dismiss-keyguard"); time.sleep(4); t = top(); note(f"重启后直接进入公韧亲子（{t}）", t == PKG)
    blocked("重启后系统设置", settings)
    # 学习结束，回到首页，再用密码卸载
    if has("还可以学习"): tap("我用完了")
    note("结束后回到首页", has("申请用手机"))
    tap("家长设置"); fill(0, "246810", True); tap("确定"); note("进入家长设置", has("每天最多用多久"))
    tap("放行 10 分钟", 14); time.sleep(2); t = top(); note(f"家长放行后能进系统设置（{t}）", t != PKG)
    sh("input keyevent 3"); time.sleep(2); tap("点这里马上恢复"); blocked("恢复管理后系统设置", settings)
    tap("家长设置"); fill(0, "246810", True); tap("确定"); tap("卸载公韧亲子", 16); fill(0, "999999"); tap("确认卸载"); note("错误密码不能卸载", PKG in sh("pm list packages " + PKG) and has("卸载以后"))
    fill(0, "246810"); tap("确认卸载"); time.sleep(4)
    n = [x for x in nodes() if x[0].upper() in ("OK", "确定", "UNINSTALL", "卸载")]
    if n: b = n[-1][2]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(5)
    note("正确密码可以卸载", PKG not in sh("pm list packages " + PKG))


try: main()
except Exception as e: note(f"测试中断：{type(e).__name__} {e}", False)
crash = sh("logcat -d -b crash | grep -A12 com.gongren | head -30")
if crash: log.append("失败 崩溃记录：" + crash)
bad = [x for x in log if x.startswith("失败")]
msg = "\n".join(log).replace("%", "%25").replace("\n", "%0A")
print(f"::{'error' if bad else 'notice'} title=device::{msg}")
sys.exit(bool(bad))
