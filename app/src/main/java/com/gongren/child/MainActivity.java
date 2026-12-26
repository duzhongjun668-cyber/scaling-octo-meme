package com.gongren.child;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.gongren.common.Ui;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 小孩端桌面，所有页面都在这里切换。 */
public class MainActivity extends Activity {
    private static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private Ui u;
    private TextView clock;
    private String screen = "";

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            boolean on = Store.learning(MainActivity.this);
            if (study() && !on) { Policy.stopLearning(MainActivity.this); home(); }
            if (clock != null) clock.setText(on ? leftText() : LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
            ui.postDelayed(this, 5_000);
        }
    };

    @Override protected void onCreate(Bundle b) { super.onCreate(b); u = new Ui(this); home(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); home(); }

    @Override protected void onResume() {
        super.onResume();
        Store.closePedia(this);
        if (!Store.learning(this)) Store.closeUse(this);
        if (Policy.isOwner(this) && Store.hasPin(this)) {
            Policy.apply(this);
            if (Policy.dpm(this).isLockTaskPermitted(getPackageName())) startLockTask();
        }
        if (study() && !Store.learning(this)) home();
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    @Override protected void onPause() { ui.removeCallbacks(tick); super.onPause(); }
    @Override public void onBackPressed() { home(); } // 桌面没有“上一层”

    private boolean study() { return screen.startsWith("study"); }
    private void page(String name, String title, String sub, boolean back) {
        screen = name;
        clock = null;
        u.begin(Ui.WHITE, Ui.TEAL);
        if (title != null) u.title(title, sub, Ui.WHITE, back ? this::home : null);
    }

    // ---------- 首页 ----------
    private void home() {
        if (!Policy.isOwner(this) && !Store.trial(this)) { setup(); return; }
        if (!Store.hasPin(this)) { firstPin(); return; }
        if (Store.learning(this)) { learn(); return; }
        screen = "home";
        u.begin(Ui.TEAL, Ui.TEAL);
        u.head.addView(u.bold(u.label("公韧亲子", 18, Ui.WHITE)), new LinearLayout.LayoutParams(0, -2, 1));
        TextView set = u.label("家长设置", 15, Ui.WHITE);
        set.setPadding(u.dp(12), u.dp(12), 0, u.dp(12));
        set.setOnClickListener(v -> parent(this::settings));
        u.head.addView(set);
        clock = u.bold(u.text(u.page, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), 68, Ui.WHITE));
        String name = Store.settings(this).optString("childName", "");
        u.bold(u.text(u.page, name.isEmpty() ? "你好" : name + "，你好", 22, Ui.WHITE));
        if (!Policy.isOwner(this)) u.text(u.page, "体验模式：其他软件还没有被禁止", 14, Ui.YELLOW);
        u.page.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        u.item(u.page, "phone", Ui.YELLOW, Ui.INK, Ui.YELLOW, Ui.INK, 68, "打电话", "打给爸爸、妈妈和家人", null, this::calls);
        u.item(u.page, "ask", Ui.WHITE, Ui.INK, Ui.WHITE, Ui.INK, 68, "申请用手机", "告诉家长想学什么", null, this::request);
        u.text(u.page, "家长输入密码后，学习功能才会打开", 14, Ui.WHITE).setGravity(Gravity.CENTER);
    }

    private void setup() {
        page("setup", "公韧亲子", "小孩单机版", false);
        LinearLayout a = u.card(u.page, "先体验");
        u.text(a, "不用恢复出厂设置，马上能试申请、输密码、学习和到时结束。不会禁止其他软件。", 16, Ui.INK);
        u.button(a, "进入体验模式", Ui.TEAL, Ui.WHITE, 56, () -> { Store.setTrial(this, true); home(); });
        LinearLayout b = u.card(u.page, "正式管理");
        u.text(b, "从开机起由公韧亲子控制整台手机，禁止安装软件、短视频、网页、游戏等，卸载必须输入家长密码。需要一台恢复过出厂设置、没有登录账号的安卓手机，再用电脑执行说明文件里的命令，然后重新打开这里。", 16, Ui.INK);
    }

    private void firstPin() {
        page("setup", "设置家长密码", "6 到 12 位数字，不要告诉小孩", false);
        EditText one = u.pin(u.page, "家长密码"), two = u.pin(u.page, "再输入一次");
        u.button(u.page, "保存", Ui.TEAL, Ui.WHITE, 56, () -> {
            String s = one.getText().toString();
            if (!s.matches("[0-9]{6,12}")) { u.toast("请输入 6 到 12 位数字"); return; }
            if (!s.equals(two.getText().toString())) { u.toast("两次输入不一样"); return; }
            Store.setPin(this, s);
            Policy.apply(this);
            if (Policy.isOwner(this)) startLockTask();
            settings();
        });
    }

    // ---------- 打电话 ----------
    private void calls() {
        page("calls", "打电话", "只能打给家长加好的人", true);
        List<String[]> list = Store.contacts(this);
        if (list.isEmpty()) u.text(u.page, "还没有联系人，请家长先添加。", 17, Ui.INK);
        int[] colors = {Ui.ORANGE, Ui.BLUE, Ui.ROSE, Ui.SLATE};
        for (int i = 0; i < list.size(); i++) {
            String[] x = list.get(i);
            u.item(u.page, "phone", colors[i % 4], Ui.WHITE, Ui.SOFT, Ui.INK, 60, x[0], null, "拨打", () -> {
                try { startActivity(new Intent(Policy.isOwner(this) ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", x[1], null))); }
                catch (RuntimeException e) { u.toast("这台手机打不出电话"); }
            });
        }
    }

    // ---------- 申请：小孩填写，家长在这台手机上输密码 ----------
    private void request() {
        page("request", "申请用手机", "填好后，请家长来输入密码", true);
        List<Integer> able = new ArrayList<>();
        for (int i = 0; i < 4; i++) if (Store.feature(this, Store.FEATURES[i])) able.add(i);
        if (able.isEmpty()) { u.text(u.page, "家长现在没有开放学习功能。", 17, Ui.INK); return; }
        boolean[] want = new boolean[4];
        int[] minutes = {40};
        LinearLayout a = u.card(u.page, "想用来做什么");
        for (int k = 0; k < able.size(); k += 2) u.pair(a, choice(able.get(k), want), k + 1 < able.size() ? choice(able.get(k + 1), want) : blank(), 56);
        u.segment(u.card(u.page, "想用多久"), new String[]{"20 分钟", "40 分钟", "60 分钟"}, 1, i -> minutes[0] = 20 * (i + 1));
        EditText note = u.field(u.card(u.page, "还想跟家长说"), "可以不写", TEXT);
        note.setMinLines(2);
        u.button(u.page, "请家长输入密码", Ui.TEAL, Ui.WHITE, 60, () -> {
            StringBuilder s = new StringBuilder(), names = new StringBuilder();
            for (int i = 0; i < 4; i++) if (want[i]) {
                s.append(s.length() > 0 ? "," : "").append(Store.FEATURES[i]);
                names.append(names.length() > 0 ? "、" : "").append(Store.NAMES[i]);
            }
            if (s.length() == 0) { u.toast("先选想做什么"); return; }
            approve(s.toString(), names.toString(), minutes[0], note.getText().toString().trim());
        });
    }

    private Button choice(int n, boolean[] want) {
        Button[] b = new Button[1];
        b[0] = u.button(null, Store.NAMES[n], Ui.WHITE, Ui.INK, 0, () -> { want[n] = !want[n]; mark(b[0], want[n]); });
        return b[0];
    }
    private Button blank() { Button b = u.button(null, "", Ui.SOFT, Ui.INK, 0, () -> { }); b.setEnabled(false); return b; }

    private void mark(Button b, boolean on) {
        b.setBackground(u.round(on ? Ui.TEAL : Ui.WHITE, 16));
        b.setTextColor(on ? Ui.WHITE : Ui.INK);
        b.setSelected(on);
    }

    private void approve(String features, String names, int minutes, String note) {
        page("approve", "请家长确认", "请把手机交给家长", true);
        LinearLayout a = u.card(u.page, "孩子想用手机");
        u.row(a, "想做", names);
        if (!note.isEmpty()) u.text(a, "他说：" + note, 16, Ui.INK);
        long left = Math.max(0, Store.dayLeft(this)) / 60_000;
        u.row(a, "今天还能用", left + " 分钟");
        int[] m = {minutes};
        u.segment(u.card(u.page, "同意多久"), new String[]{"20 分钟", "40 分钟", "60 分钟"}, minutes / 20 - 1, i -> m[0] = 20 * (i + 1));
        LinearLayout b = u.card(u.page, "家长密码");
        EditText pin = u.pin(b, "请不要让孩子看到");
        pin.setTextSize(24);
        u.button(u.page, "同意，开始学习", Ui.TEAL, Ui.WHITE, 60, () -> {
            if (!check(pin)) return;
            long now = Store.dayLeft(this);
            if (now < 60_000) { u.toast("今天的时间已经用完了，可以在家长设置里调高"); return; }
            Policy.startLearning(this, Math.min(m[0] * 60_000L, now), features);
            home();
        });
        u.button(u.page, "这次不行", Ui.SOFT, Ui.INK, 56, this::home);
    }

    private boolean check(EditText pin) {
        String s = pin.getText().toString();
        pin.setText("");
        if (Store.checkPin(this, s)) return true;
        u.toast(Store.waitSeconds(this) > 0 ? "错误次数太多，请 " + Store.waitSeconds(this) + " 秒后再试" : "密码不对");
        return false;
    }

    // ---------- 学习 ----------
    private void learn() {
        page("study", null, null, false);
        LinearLayout t = u.box(LinearLayout.VERTICAL);
        t.addView(u.bold(u.label("还可以学习", 17, Ui.WHITE)));
        clock = u.bold(u.label(leftText(), 38, Ui.WHITE));
        t.addView(clock);
        u.head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        u.head.addView(u.button(null, "打电话", Ui.YELLOW, Ui.INK, 0, this::calls), new LinearLayout.LayoutParams(u.dp(104), u.dp(56)));

        LinearLayout[] tile = new LinearLayout[4];
        int n = 0;
        if (Store.open(this, "search")) tile[n++] = u.tile("find", Ui.BLUE, "查资料", "有问题就问 AI", () -> chat("search", "查资料", "AI 直接回答，不打开网页", "输入问题"));
        if (Store.open(this, "practice")) tile[n++] = u.tile("pen", Ui.ORANGE, "年级练习", Store.grade(this) + " 年级", this::practice);
        if (Store.open(this, "pedia")) tile[n++] = u.tile("globe", Ui.GREEN, "斑马百科", "看世界，学科学", this::pedia);
        if (Store.open(this, "class")) tile[n++] = u.tile("board", Ui.ROSE, "AI 课堂", "一对一慢慢讲", () -> chat("class", "AI 课堂", "一次学一小步", "今天想学什么？"));
        for (int i = 0; i < n; i += 2) u.tiles(u.page, tile[i], i + 1 < n ? tile[i + 1] : null);
        u.button(u.page, "我用完了", Ui.SOFT, Ui.INK, 56, () -> {
            Policy.stopLearning(this);
            home();
        });
    }

    private void pedia() {
        long left = Store.pediaLeft(this);
        page("study-pedia", "斑马百科", "会打开家长装好的斑马百科", true);
        u.hero(u.page, "globe", Ui.GREEN, left > 0 ? "准备好去探索了吗？" : "今天看够啦",
                left > 0 ? "今天还可以看 " + (left + 59_999) / 60_000 + " 分钟，到时会自动回来。" : "明天再来看新的内容吧。");
        if (left > 0) u.button(u.page, "打开斑马百科", Ui.TEAL, Ui.WHITE, 60, () -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(Policy.PEDIA);
            if (i == null) { u.toast("还没有安装斑马百科，请家长先装好"); return; }
            Store.openPedia(this);
            Policy.apply(this);
            startActivity(i);
        });
    }

    private int right, total;
    private void practice() { right = 0; total = 0; question(); }

    private void question() {
        int goal = Math.max(1, Store.settings(this).optInt("practiceCount", 10));
        page("study-practice", "年级练习", Store.grade(this) + " 年级数学", true);
        if (total >= goal) {
            u.hero(u.page, "pen", Ui.ORANGE, "完成了 " + total + " 题", "答对 " + right + " 题。");
            u.button(u.page, "再练一组", Ui.TEAL, Ui.WHITE, 56, this::practice);
            u.button(u.page, "回到学习首页", Ui.SOFT, Ui.INK, 56, this::home);
            return;
        }
        Practice q = Practice.next(Store.grade(this), random);
        u.row(u.page, "第 " + (total + 1) + " 题，共 " + goal + " 题", "做对 " + right + " 题");
        u.bold(u.text(u.card(u.page, null), q.question, 22, Ui.INK));
        Button[] b = new Button[4];
        int[] pick = {-1};
        boolean[] done = {false};
        for (int i = 0; i < 4; i++) {
            int n = i;
            b[i] = u.button(null, String.valueOf(q.choices.get(i)), Ui.SOFT, Ui.INK, 0, () -> {
                if (done[0]) return;
                pick[0] = n;
                for (int k = 0; k < 4; k++) { b[k].setBackground(u.round(k == n ? Ui.TEAL : Ui.SOFT, 18)); b[k].setTextColor(k == n ? Ui.WHITE : Ui.INK); }
            });
            b[i].setTextSize(24);
        }
        u.pair(u.page, b[0], b[1], 72);
        u.pair(u.page, b[2], b[3], 72);
        TextView say = u.text(u.page, "", 17, Ui.INK);
        Button[] submit = new Button[1];
        submit[0] = u.button(null, "提交答案", Ui.TEAL, Ui.WHITE, 0, () -> {
            if (done[0]) { question(); return; }
            if (pick[0] < 0) { u.toast("先选一个答案"); return; }
            done[0] = true;
            total++;
            boolean ok = q.choices.get(pick[0]) == q.answer;
            if (ok) right++;
            say.setText(ok ? "答对了！" : "正确答案是 " + q.answer + "。" + q.hint);
            submit[0].setText("下一题");
            Store.addCount(this, "practice", 1);
            if (ok) Store.addCount(this, "right", 1);
        });
        u.pair(u.page, u.button(null, "给点提示", Ui.SOFT, Ui.INK, 0, () -> { if (!done[0]) say.setText(q.hint); }), submit[0], 56);
    }

    private void chat(String mode, String title, String sub, String hint) {
        page("study-chat", title, sub, true);
        String key = Store.p(this).getString("aiKey", "");
        if (key.isEmpty()) { u.text(u.page, "家长还没有设置 AI。设置好以后就能提问了。", 17, Ui.INK); return; }
        u.text(u.page, "AI 也会答错，重要的内容请和家长或老师确认。", 14, Ui.GREY);
        LinearLayout log = u.box(LinearLayout.VERTICAL);
        u.page.addView(log);
        u.foot.setPadding(u.dp(24), u.dp(8), u.dp(24), u.dp(16));
        EditText in = u.field(null, hint, TEXT);
        in.setMaxLines(3);
        u.foot.addView(in, new LinearLayout.LayoutParams(0, -2, 1));
        JSONArray messages = new JSONArray();
        boolean[] busy = {false};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(u.dp(84), u.dp(52));
        lp.leftMargin = u.dp(8);
        u.foot.addView(u.button(null, "发送", Ui.TEAL, Ui.WHITE, 0, () -> {
            String s = in.getText().toString().trim();
            if (busy[0] || s.isEmpty()) return;
            if (s.length() > 500) { u.toast("问题太长了，分开问吧"); return; }
            if (Store.count(this, LocalDate.now().toString(), "ai") >= Store.settings(this).optInt("aiLimit", 30)) { u.toast("今天的提问次数用完了"); return; }
            busy[0] = true;
            in.setText("");
            say(log, s, true);
            TextView reply = say(log, "正在想……", false);
            messages.put(json("role", "user", "content", s));
            int grade = Store.grade(this);
            new Thread(() -> {
                String a = null, e = null;
                try { a = Ai.ask(key, mode, grade, messages); }
                catch (java.net.SocketTimeoutException | java.net.UnknownHostException | java.net.ConnectException x) { e = "没有连上网络，请稍后再试"; }
                catch (java.io.IOException x) { e = x.getMessage(); }
                catch (Exception x) { e = "AI 暂时没有回答，请再问一次"; }
                String answer = a, error = e;
                ui.post(() -> {
                    busy[0] = false;
                    if (answer == null) messages.remove(messages.length() - 1);
                    else { messages.put(json("role", "assistant", "content", answer)); Store.addCount(this, "ai", 1); }
                    reply.setText(answer == null ? error : answer);
                });
            }).start();
        }), lp);
    }

    private TextView say(LinearLayout log, String s, boolean me) {
        TextView t = u.label(s, 17, me ? Ui.WHITE : Ui.INK);
        t.setBackground(u.round(me ? Ui.BLUE : Ui.SOFT, 18));
        t.setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = me ? Gravity.END : Gravity.START;
        lp.topMargin = u.dp(12);
        if (me) lp.leftMargin = u.dp(48); else lp.rightMargin = u.dp(32);
        log.addView(t, lp);
        return t;
    }

    // ---------- 家长设置 ----------
    private void choose(String title, String key, int[] values, String unit, int fallback) {
        String[] names = new String[values.length];
        int now = Store.settings(this).optInt(key, fallback), at = -1;
        for (int i = 0; i < values.length; i++) { names[i] = values[i] + unit; if (values[i] == now) at = i; }
        u.segment(u.card(u.page, title), names, at, i -> Store.set(this, key, values[i]));
    }

    private void settings() {
        page("settings", "家长设置", "改完请返回首页，再把手机交给孩子", true);
        String today = LocalDate.now().toString();
        LinearLayout a = u.card(u.page, "今天");
        u.row(a, "已用", Store.used(this) / 60_000 + " 分钟");
        u.row(a, "练习", Store.count(this, today, "practice") + " 题，对 " + Store.count(this, today, "right") + " 题");
        u.row(a, "问 AI", Store.count(this, today, "ai") + " 次");
        u.button(a, "最近 7 天", Ui.WHITE, Ui.INK, 48, this::report);
        choose("每天最多用多久", "dailyMinutes", new int[]{30, 45, 60, 90}, " 分", 60);
        LinearLayout f = u.card(u.page, "开放哪些功能");
        for (int i = 0; i < 4; i++) {
            String k = Store.FEATURES[i];
            u.text(f, Store.NAMES[i], 15, Ui.INK);
            u.segment(f, new String[]{"开放", "关闭"}, Store.feature(this, k) ? 0 : 1, n -> Store.set(this, "on_" + k, n == 0));
        }
        u.segment(u.card(u.page, "年级"), new String[]{"一", "二", "三", "四", "五", "六"}, Store.grade(this) - 1, i -> Store.set(this, "grade", i + 1));
        choose("每组练习", "practiceCount", new int[]{5, 10, 20}, " 题", 10);
        choose("斑马百科每天", "pediaMinutes", new int[]{10, 20, 30}, " 分钟", 20);

        LinearLayout b = u.card(u.page, "孩子的称呼和联系人");
        EditText name = u.field(b, "小名，可以不填", InputType.TYPE_CLASS_TEXT);
        name.setText(Store.settings(this).optString("childName", ""));
        u.text(b, "每行一个：名字,号码", 14, Ui.GREY);
        EditText people = u.field(b, "妈妈,号码", TEXT);
        StringBuilder s = new StringBuilder();
        for (String[] x : Store.contacts(this)) s.append(x[0]).append(",").append(x[1]).append("\n");
        people.setText(s.toString());
        people.setMinLines(3);
        u.button(b, "保存", Ui.TEAL, Ui.WHITE, 52, () -> {
            JSONArray list = new JSONArray();
            for (String line : people.getText().toString().split("\n")) {
                String[] x = line.trim().split("[,，]", 2);
                if (x.length == 2) list.put(json("name", x[0].trim(), "number", x[1].trim()));
            }
            Store.set(this, "contacts", list);
            Store.set(this, "childName", name.getText().toString().trim());
            u.toast("已保存 " + Store.contacts(this).size() + " 个联系人");
        });

        LinearLayout d = u.card(u.page, "AI（查资料、AI 课堂）");
        boolean has = !Store.p(this).getString("aiKey", "").isEmpty();
        u.text(d, has ? "已设置密钥。孩子的提问会发送给 DeepSeek。" : "填写家长自己的 DeepSeek 密钥后才能用，费用由该账户承担。孩子的提问会发送给 DeepSeek。", 15, Ui.INK);
        EditText key = u.field(d, has ? "填写新密钥可更换" : "DeepSeek 密钥", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        u.button(d, "保存密钥", Ui.TEAL, Ui.WHITE, 52, () -> {
            String k = key.getText().toString().trim();
            if (k.isEmpty()) { u.toast("请先填写密钥"); return; }
            Store.p(this).edit().putString("aiKey", k).commit();
            key.setText("");
            u.toast("已保存");
        });
        if (has) u.button(d, "删除密钥", Ui.WHITE, Ui.INK, 48, () -> { Store.p(this).edit().remove("aiKey").commit(); settings(); });
        choose("每天最多问 AI", "aiLimit", new int[]{10, 30, 60}, " 次", 30);

        LinearLayout e = u.card(u.page, "更换家长密码");
        EditText pin = u.pin(e, "新密码，6 到 12 位数字");
        u.button(e, "更换", Ui.WHITE, Ui.INK, 48, () -> {
            if (!pin.getText().toString().matches("[0-9]{6,12}")) { u.toast("请输入 6 到 12 位数字"); return; }
            Store.setPin(this, pin.getText().toString());
            pin.setText("");
            u.toast("密码已更换");
        });
        u.button(u.page, "卸载公韧亲子", Ui.RED, Ui.WHITE, 56, this::uninstall);
    }

    // ---------- 卸载：必须再输一次家长密码 ----------
    private void uninstall() {
        page("uninstall", "卸载公韧亲子", "必须由家长输入密码", true);
        boolean owner = Policy.isOwner(this);
        LinearLayout a = u.card(u.page, "卸载以后");
        u.text(a, "• 所有禁止规则都会取消，手机恢复普通状态\n• 这台手机里的设置和学习记录会删除"
                + (owner ? "\n• 以后要再用，需要重新用电脑设置" : ""), 16, Ui.INK);
        if (!owner) u.text(a, "现在是体验模式，没有接管手机，所以系统设置里也能直接卸载。正式管理后，只能在这里输密码卸载。", 14, Ui.GREY);
        EditText pin = u.pin(u.card(u.page, "家长密码"), "请不要让孩子看到");
        pin.setTextSize(24);
        u.button(u.page, "确认卸载", Ui.RED, Ui.WHITE, 60, () -> {
            if (!check(pin)) return;
            free();
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", getPackageName(), null)));
        });
        u.button(u.page, owner ? "只解除管理，不卸载" : "只退出体验模式", Ui.SOFT, Ui.INK, 56, () -> { if (check(pin)) free(); });
        u.button(u.page, "不卸载了", Ui.SOFT, Ui.INK, 56, this::home);
    }

    /** 撤掉所有控制。之后系统才允许卸载。 */
    private void free() {
        Policy.stopLearning(this);
        if (Policy.isOwner(this)) {
            try { stopLockTask(); } catch (RuntimeException ignored) { }
            Policy.release(this);
        }
        Store.setTrial(this, false);
        home();
    }

    private void report() {
        page("report", "最近 7 天", "只保存在这台手机里", false);
        LinearLayout a = u.card(u.page, null);
        for (int i = 0; i < 7; i++) {
            LocalDate d = LocalDate.now().minusDays(i);
            String k = d.toString();
            u.row(a, d.getMonthValue() + " 月 " + d.getDayOfMonth() + " 日", Store.count(this, k, "seconds") / 60 + " 分钟，对 " + Store.count(this, k, "right") + "/" + Store.count(this, k, "practice") + " 题");
        }
        u.button(u.page, "返回家长设置", Ui.TEAL, Ui.WHITE, 56, this::settings);
    }

    /** 验证家长密码后才执行。 */
    private void parent(Runnable then) {
        EditText in = u.pin(null, "家长密码");
        new AlertDialog.Builder(this).setTitle("请家长输入密码").setView(in).setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> { if (check(in)) then.run(); }).show();
    }

    private String leftText() { return Math.max(1, (Store.until(this) - System.currentTimeMillis() + 59_999) / 60_000) + " 分钟"; }

    static JSONObject json(Object... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); }
        catch (JSONException e) { throw new IllegalStateException(e); }
        return o;
    }
}
