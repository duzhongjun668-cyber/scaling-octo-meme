package com.gongren.child;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.UserManager;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 全面禁止的核心：白名单。
 * 不在名单里的软件一律打不开，所以短视频、浏览器、游戏不需要逐个识别。
 */
final class Policy {
    static final String PEDIA = "com.fenbi.android.pedia"; // 斑马百科
    static final String DEEPSEEK = "com.deepseek.chat";

    private static final String[] RULES = {
            UserManager.DISALLOW_INSTALL_APPS,
            UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES,
            UserManager.DISALLOW_UNINSTALL_APPS,
            UserManager.DISALLOW_APPS_CONTROL,
            UserManager.DISALLOW_CONFIG_DATE_TIME, // 防止改时间延长学习时段
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_ADD_USER,
            // 验证阶段故意不禁止“恢复出厂设置”和“USB 调试”，万一出错还能救回手机
    };

    private Policy() { }

    static DevicePolicyManager dpm(Context c) { return c.getSystemService(DevicePolicyManager.class); }
    static ComponentName admin(Context c) { return new ComponentName(c, AdminReceiver.class); }
    static boolean isOwner(Context c) { return dpm(c).isDeviceOwnerApp(c.getPackageName()); }
    static boolean pediaInstalled(Context c) { return c.getPackageManager().getLaunchIntentForPackage(PEDIA) != null; }

    static void showHome(Context c) {
        c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    /** 按当前状态套用全部规则，可重复调用。 */
    static void apply(Context c) {
        if (!Store.hasPin(c)) return;
        if (!isOwner(c)) { if (Store.guard(c)) schedule(c); return; }
        DevicePolicyManager d = dpm(c);
        ComponentName a = admin(c);
        for (String r : RULES) d.addUserRestriction(a, r);
        d.setPermissionGrantState(a, c.getPackageName(), Manifest.permission.CALL_PHONE,
                DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);

        IntentFilter home = new IntentFilter(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addCategory(Intent.CATEGORY_DEFAULT);
        d.clearPackagePersistentPreferredActivities(a, c.getPackageName());
        d.addPersistentPreferredActivity(a, home, new ComponentName(c, MainActivity.class));

        // 去掉滑动锁屏，开机后直接进入公韧亲子（手机自己设了锁屏密码时，系统不允许去掉）
        d.setKeyguardDisabled(a, true);
        // 任何人都不能从系统里直接卸载，只能走“输入家长密码卸载”
        d.setUninstallBlocked(a, c.getPackageName(), true);

        // 名单缩小后，系统会关掉已不在名单里的软件（如时间到时的斑马百科）
        d.setLockTaskPackages(a, allowed(c));
        d.setLockTaskFeatures(a, DevicePolicyManager.LOCK_TASK_FEATURE_HOME
                | DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
                | DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD
                | DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS);
        schedule(c);
    }

    private static String[] allowed(Context c) { return allowedSet(c).toArray(new String[0]); }

    static Set<String> allowedSet(Context c) {
        Set<String> s = new LinkedHashSet<>();
        s.add(c.getPackageName());
        String dialer = c.getSystemService(TelecomManager.class).getDefaultDialerPackage();
        if (dialer != null) s.add(dialer);
        // 不同品牌的通话界面可能在单独的软件里
        s.add("com.android.incallui");
        s.add("com.android.server.telecom");
        s.add("com.android.phone");
        if (Store.open(c, "pedia") && Store.pediaUntil(c) > System.currentTimeMillis()) s.add(PEDIA);
        if (Store.open(c, "search") || Store.open(c, "class")) s.add(DEEPSEEK);
        return s;
    }

    // ---- 简易接管需要的几个开关 ----
    static boolean isHome(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && c.getPackageName().equals(r.activityInfo.packageName);
    }
    static boolean isAdmin(Context c) { return dpm(c).isAdminActive(admin(c)); }
    static boolean guardOn(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && (":" + on + ":").contains(":" + new ComponentName(c, Guard.class).flattenToString() + ":");
    }
    static boolean canCall(Context c) { return c.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED; }
    static boolean ready(Context c) { return isHome(c) && isAdmin(c) && guardOn(c); }

    static void startLearning(Context c, long millis, String features) {
        Store.closePedia(c);
        Store.closeUse(c);
        Store.setUntil(c, System.currentTimeMillis() + millis, features);
        Store.openUse(c);
        apply(c);
    }

    static void stopLearning(Context c) {
        Store.closePedia(c);
        Store.closeUse(c);
        Store.setUntil(c, 0, "");
        apply(c);
    }

    private static void schedule(Context c) {
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, TimeReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi);
        long now = System.currentTimeMillis(), at = Long.MAX_VALUE;
        for (long t : new long[]{Store.until(c), Store.pediaUntil(c), Store.pauseEnd(c)}) if (t > now) at = Math.min(at, t);
        if (at == Long.MAX_VALUE) return;
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    /** 家长解除管理：撤掉所有规则，手机恢复正常。 */
    static void release(Context c) {
        DevicePolicyManager d = dpm(c);
        ComponentName a = admin(c);
        Store.setUntil(c, 0, "");
        schedule(c);
        for (String r : RULES) d.clearUserRestriction(a, r);
        d.clearPackagePersistentPreferredActivities(a, c.getPackageName());
        d.setLockTaskPackages(a, new String[0]);
        d.setKeyguardDisabled(a, false);
        d.setUninstallBlocked(a, c.getPackageName(), false);
        d.clearDeviceOwnerApp(c.getPackageName());
    }
}
