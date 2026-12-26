package com.gongren.common;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.function.IntConsumer;

/** 两端共用的版面零件，颜色和圆角与设计稿一致。 */
public final class Ui {
    public static final int INK = 0xFF1F1A33, TEAL = 0xFF0B7068, YELLOW = 0xFFFFCF3A, SOFT = 0xFFF4F1EA, WHITE = 0xFFFFFFFF,
            RED = 0xFFD23A26, BLUE = 0xFF1F5FB0, ORANGE = 0xFFB8500C, GREEN = 0xFF1C7A3F, ROSE = 0xFFA3324F, GREY = 0xFF5B566E, SLATE = 0xFF3D3A4D;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public final Activity a;
    /** 页头、可滚动内容、底部固定区。 */
    public LinearLayout head, page, foot;

    public Ui(Activity a) { this.a = a; }

    public int dp(int v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }
    public void toast(String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }

    // ---- 页面骨架 ----
    public void begin(int bg, int headColor) {
        LinearLayout root = box(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        head = box(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundColor(headColor);
        head.setPadding(dp(24), dp(22), dp(24), dp(22));
        root.addView(head);
        page = box(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(8), dp(24), dp(24));
        ScrollView s = new ScrollView(a);
        s.setFillViewport(true);
        s.addView(page);
        root.addView(s, new LinearLayout.LayoutParams(MATCH, 0, 1));
        foot = box(LinearLayout.HORIZONTAL);
        root.addView(foot);
        a.getWindow().setStatusBarColor(headColor);
        a.getWindow().getDecorView().setSystemUiVisibility(headColor == TEAL ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        a.setContentView(root);
    }

    public void title(String t, String sub, int color, Runnable back) {
        if (back != null) {
            ImageView v = icon("back", INK, WHITE, 44, 14);
            v.setContentDescription("返回");
            v.setOnClickListener(x -> back.run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
            lp.rightMargin = dp(14);
            head.addView(v, lp);
        }
        LinearLayout c = box(LinearLayout.VERTICAL);
        c.addView(bold(label(t, 27, color)));
        if (sub != null) c.addView(label(sub, 14, color));
        head.addView(c, new LinearLayout.LayoutParams(0, WRAP, 1));
    }

    public void nav(String[] names, int current, IntConsumer go) {
        for (int i = 0; i < names.length; i++) {
            int n = i;
            TextView t = label(names[i], 16, i == current ? TEAL : GREY);
            if (i == current) bold(t);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> go.accept(n));
            foot.addView(t, new LinearLayout.LayoutParams(0, dp(60), 1));
        }
    }

    // ---- 零件 ----
    public LinearLayout box(int orientation) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(orientation);
        return l;
    }

    public GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    public <T extends View> T add(LinearLayout p, T v, int height, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, height < 0 ? WRAP : dp(height));
        lp.topMargin = dp(top);
        p.addView(v, lp);
        return v;
    }

    public LinearLayout card(LinearLayout p, String title) {
        LinearLayout c = box(LinearLayout.VERTICAL);
        c.setBackground(round(SOFT, 18));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(p, c, -1, 14);
        if (title != null) c.addView(bold(label(title, 18, INK)));
        return c;
    }

    public TextView label(String s, int sp, int color) {
        TextView v = new TextView(a);
        v.setText(s);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setPadding(0, dp(3), 0, dp(3));
        return v;
    }

    public TextView bold(TextView v) { v.setTypeface(Typeface.DEFAULT_BOLD); return v; }

    public TextView text(LinearLayout p, String s, int sp, int color) { return add(p, label(s, sp, color), -1, 6); }

    public void row(LinearLayout p, String left, String right) {
        LinearLayout r = box(LinearLayout.HORIZONTAL);
        r.addView(label(left, 16, INK), new LinearLayout.LayoutParams(0, WRAP, 1));
        r.addView(bold(label(right, 16, INK)));
        add(p, r, -1, 4);
    }

    public Button button(LinearLayout p, String s, int bg, int fg, int height, Runnable run) {
        Button b = new Button(a);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(bg, 16));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> run.run());
        if (p != null) add(p, b, height, 12);
        return b;
    }

    /** 两个按钮并排。 */
    public void pair(LinearLayout p, Button left, Button right, int height) {
        LinearLayout r = box(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(height), 1), m = new LinearLayout.LayoutParams(0, dp(height), 1);
        m.leftMargin = dp(10);
        r.addView(left, l);
        r.addView(right, m);
        add(p, r, -1, 12);
    }

    /** 单选条；点击后立即变色并回调。 */
    public void segment(LinearLayout p, String[] names, int current, IntConsumer pick) {
        LinearLayout r = box(LinearLayout.HORIZONTAL);
        r.setBackground(round(WHITE, 12));
        Button[] all = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            int n = i;
            all[i] = button(null, names[i], WHITE, INK, 0, () -> { paint(all, n); pick.accept(n); });
            all[i].setTextSize(15);
            all[i].setMinWidth(0);
            all[i].setMinimumWidth(0);
            all[i].setPadding(dp(2), 0, dp(2), 0);
            r.addView(all[i], new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        paint(all, current);
        add(p, r, -1, 8);
    }

    private void paint(Button[] all, int on) {
        for (int i = 0; i < all.length; i++) {
            all[i].setBackground(round(i == on ? TEAL : WHITE, 12));
            all[i].setTextColor(i == on ? WHITE : INK);
            all[i].setSelected(i == on);
        }
    }

    public ImageView icon(String name, int fg, int bg, int size, int radius) {
        ImageView v = new ImageView(a);
        v.setImageResource(a.getResources().getIdentifier("ic_" + name, "drawable", a.getPackageName()));
        v.setImageTintList(ColorStateList.valueOf(fg));
        v.setBackground(round(bg, radius));
        int pad = dp(size * 22 / 100);
        v.setPadding(pad, pad, pad, pad);
        return v;
    }

    /** 图标在左、文字在右的整行按钮。 */
    public void item(LinearLayout p, String icon, int iconBg, int iconFg, int bg, int fg, int size, String t, String sub, String right, Runnable run) {
        LinearLayout r = box(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(round(bg, 20));
        r.setPadding(dp(14), dp(12), dp(16), dp(12));
        ImageView v = icon(icon, iconFg, iconBg, size, size * 29 / 100);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        lp.rightMargin = dp(14);
        r.addView(v, lp);
        LinearLayout c = box(LinearLayout.VERTICAL);
        c.addView(bold(label(t, size > 60 ? 26 : 17, fg)));
        if (sub != null) c.addView(label(sub, 14, fg));
        r.addView(c, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (right != null) r.addView(bold(label(right, 14, TEAL)));
        r.setOnClickListener(x -> run.run());
        add(p, r, -1, 12);
    }

    /** 学习首页的彩色方块。 */
    public LinearLayout tile(String icon, int bg, String t, String sub, Runnable run) {
        LinearLayout c = box(LinearLayout.VERTICAL);
        c.setBackground(round(bg, 24));
        c.setPadding(dp(16), dp(16), dp(16), dp(14));
        c.addView(icon(icon, WHITE, bg, 56, 0), new LinearLayout.LayoutParams(dp(56), dp(56)));
        c.addView(new View(a), new LinearLayout.LayoutParams(MATCH, 0, 1));
        c.addView(bold(label(t, 20, WHITE)));
        c.addView(label(sub, 14, WHITE));
        c.setOnClickListener(v -> run.run());
        return c;
    }

    public void tiles(LinearLayout p, LinearLayout left, LinearLayout right) {
        LinearLayout r = box(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(164), 1), m = new LinearLayout.LayoutParams(0, dp(164), 1);
        m.leftMargin = dp(10);
        r.addView(left, l);
        if (right != null) r.addView(right, m); else r.addView(new View(a), m);
        add(p, r, -1, 12);
    }

    public void hero(LinearLayout p, String icon, int bg, String t, String sub) {
        LinearLayout c = box(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(icon(icon, WHITE, bg, 112, 32), new LinearLayout.LayoutParams(dp(112), dp(112)));
        TextView x = bold(label(t, 28, INK)), y = label(sub, 16, INK);
        x.setGravity(Gravity.CENTER);
        y.setGravity(Gravity.CENTER);
        x.setPadding(0, dp(16), 0, dp(6));
        c.addView(x);
        c.addView(y);
        add(p, c, -1, 60);
    }

    public EditText field(LinearLayout p, String hint, int type) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setInputType(type);
        e.setTextSize(17);
        e.setTextColor(INK);
        GradientDrawable g = round(WHITE, 12);
        g.setStroke(dp(2), INK);
        e.setBackground(g);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        if (p != null) add(p, e, -1, 8);
        return e;
    }

    public EditText pin(LinearLayout p, String hint) { return field(p, hint, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD); }
}
