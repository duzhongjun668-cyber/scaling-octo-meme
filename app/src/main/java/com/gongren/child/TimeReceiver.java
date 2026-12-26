package com.gongren.child;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 学习时间到、斑马百科时间到、家长暂停结束，或手机重启后，重新套用规则并回到首页。 */
public class TimeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        boolean owner = Policy.isOwner(c);
        if (!owner && !Store.guard(c)) return;
        Store.closePedia(c);
        Policy.apply(c);
        if (Guard.instance != null) Guard.instance.goHome(); else Policy.showHome(c);
    }
}
