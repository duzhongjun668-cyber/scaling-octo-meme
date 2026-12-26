package com.gongren.child;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

/** 系统通过它识别“设备管理者”。打开后，要先取消它才能卸载。 */
public class AdminReceiver extends DeviceAdminReceiver {
    @Override public CharSequence onDisableRequested(Context c, Intent i) {
        return "关闭后，公韧亲子就不能防止卸载了。请由家长在公韧亲子的“家长设置”里操作。";
    }
}
