package com.gongren.child;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.HashSet;
import java.util.Set;

/**
 * 不恢复出厂设置时的“守门人”。
 * 只看“现在打开的是哪个软件”，不读取屏幕上的文字和输入内容。名单以外的一打开就退回公韧亲子。
 */
public class Guard extends AccessibilityService {
    static Guard instance;
    private final Set<String> keyboards = new HashSet<>();

    @Override protected void onServiceConnected() {
        instance = this;
        for (InputMethodInfo i : getSystemService(InputMethodManager.class).getEnabledInputMethodList()) keyboards.add(i.getPackageName());
        if (Store.guard(this)) Policy.apply(this);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        if (!Store.guard(this) || Store.paused(this) || MainActivity.front) return;
        String p = e.getPackageName().toString();
        if (p.equals("android") || p.equals("com.android.systemui") || keyboards.contains(p)) return;
        if (!Policy.allowedSet(this).contains(p)) goHome();
    }

    /** 退回桌面；公韧亲子就是桌面，所以会回到首页。 */
    void goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME);
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    @Override public void onInterrupt() { }
    @Override public void onDestroy() { instance = null; super.onDestroy(); }
}
