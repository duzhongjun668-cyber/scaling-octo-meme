package com.gongren.child;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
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
    static boolean front; // 公韧亲子正显示在屏幕上

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            boolean on = Store.learning(MainActivity.this);
            if (study() && !on) { Policy.stopLearning(MainActivity.this); home(); }
            if (clock != null) clock.setText(on ? leftText() : LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
            ui.postDelayed(this, 5_000);
        }
    };

    @Override protected void onCreate(Bundle b) { super.onCreate(b); u = new Ui(this); home(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (screen.equals("wizard")) wizard(); else home(); }

    @Override protected void onResume() {
        super.onResume();
        front = true;
        Store.closePedia(this);
        if (!Store.learning(this)) Store.closeUse(this);
        if (Policy.isOwner(this) && Store.hasPin(this)) {
            Policy.apply(this);
            if (Policy.dpm(this).isLockTaskPermitted(getPackageName())) startLockTask();
        }
        if (Store.guard(this)) Policy.apply(this);
        if (screen.equals("wizard")) wizard();
        else if (screen.equals("home") || (study() && !Store.learning(this))) home();
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    @Override protected void onPause() { front = false; ui.removeCallbacks(tick); super.onPause(); }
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
        boolean owner = Policy.isOwner(this), guard = Store.guard(this);
        if (!owner && !guard && !Store.trial(this) && !Store.wizard(this)) { setup(); return; }
        if (!Store.hasPin(this)) { firstPin(); return; }
        if (Store.wizard(this)) { wizard(); return; }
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
        if (!owner && !guard) u.text(u.page, "体验模式：其他软件还没有被禁止", 14, Ui.YELLOW);
        if (guard && !Policy.ready(this)) u.button(u.page, "管理没有全部打开，请家长来检查", Ui.RED, Ui.WHITE, 52, () -> parent(this::repair));
        if (guard && Store.paused(this)) u.button(u.page, "现在是暂停状态，点这里马上恢复管理", Ui.YELLOW, Ui.INK, 52, () -> { Store.pause(this, 0); Policy.apply(this); home(); });
        u.page.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        u.item(u.page, "phone", Ui.YELLOW, Ui.INK, Ui.YELLOW, Ui.INK, 68, "打电话", "打给爸爸、妈妈和家人", null, this::calls);
        u.item(u.page, "ask", Ui.WHITE, Ui.INK, Ui.WHITE, Ui.INK, 68, "申请用手机", "告诉家长想学什么", null, this::request);
        u.text(u.page, "家长输入密码后，学习功能才会打开", 14, Ui.WHITE).setGravity(Gravity.CENTER);
    }

    private void setup() {
        page("setup", "公韧亲子", "小孩单机版", false);
        LinearLayout a = u.card(u.page, "接管这台手机");
        u.text(a, "不用恢复出厂设置，也不用电脑。家长跟着提示打开几个开关，大约 3 分钟。之后开机就进入公韧亲子，其他软件一打开就会退回来，卸载要输家长密码。", 16, Ui.INK);
        u.button(a, "开始设置", Ui.TEAL, Ui.WHITE, 56, () -> { Store.setWizard(this, true); home(); });
        LinearLayout b = u.card(u.page, "先看看流程");
        u.text(b, "只体验申请、输密码和学习，不会禁止其他软件。", 16, Ui.INK);
        u.button(b, "进入体验模式", Ui.WHITE, Ui.INK, 52, () -> { Store.setTrial(this, true); home(); });
    }

    // ---------- 设置向导：每个开关都由家长亲手打开 ----------
    private void repair() { Store.pause(this, 10); Policy.apply(this); wizard(); }

    private void wizard() {
        page("wizard", "接管这台手机", "请家长操作，打开后会自动打勾", false);
        step("1. 允许拨打电话", "让孩子能一键打给家长。", Policy.canCall(this), "去允许", () -> requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, 1));
        step("2. 打开“公韧亲子 管理”", "进入后找“已下载的应用”或“已安装的服务”，点“公韧亲子 管理”，打开开关。它只看当前打开的是哪个软件，不读取屏幕内容。", Policy.guardOn(this), "去打开", () -> go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        if (!Policy.guardOn(this)) {
            LinearLayout h = u.card(u.page, null);
            u.text(h, "开关是灰色，或提示“受限制的设置”？先点一次那个开关，再点下面的按钮，在右上角三个点里选“允许受限制的设置”，然后回到第 2 步。", 15, Ui.INK);
            u.button(h, "打开应用信息", Ui.WHITE, Ui.INK, 48, () -> go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));
        }
        step("3. 防止被直接卸载", "打开“设备管理”。以后卸载要在公韧亲子里输家长密码。", Policy.isAdmin(this), "去打开", () -> go(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, Policy.admin(this)).putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "防止小孩直接卸载公韧亲子。")));
        step("4. 设为手机桌面", "选“公韧亲子”。这样开机和按主页键都会进入这里。", Policy.isHome(this), "去设置", () -> go(new Intent(Settings.ACTION_HOME_SETTINGS)));
        LinearLayout k = u.card(u.page, "5. 不让系统关掉它");
        u.text(k, "在电池设置里把公韧亲子设为“不限制”。小米、华为、OPPO、vivo 还要在手机管家里允许“自启动”。", 15, Ui.INK);
        u.button(k, "打开电池设置", Ui.WHITE, Ui.INK, 48, () -> go(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        LinearLayout d = u.card(u.page, "6. 登录 DeepSeek（要用 AI 才需要）");
        u.text(d, "先装好 DeepSeek 并由家长登录一次。以后孩子点一下就能进去，不用填密钥。", 15, Ui.INK);
        u.button(d, "打开 DeepSeek", Ui.WHITE, Ui.INK, 48, this::login);
        boolean ok = Policy.ready(this);
        u.button(u.page, ok ? "开始管理" : "第 2、3、4 步都打勾后才能开始", ok ? Ui.TEAL : Ui.SOFT, ok ? Ui.WHITE : Ui.GREY, 60, () -> {
            if (!Policy.ready(this)) { u.toast("还有步骤没有完成"); wizard(); return; }
            Store.setTrial(this, false);
            Store.setGuard(this, true);
            Policy.apply(this);
            u.toast("管理已生效");
            home();
        });
        if (!Store.guard(this)) u.button(u.page, "先不设置", Ui.SOFT, Ui.INK, 52, () -> { Store.setWizard(this, false); home(); });
        else u.button(u.page, "返回首页", Ui.SOFT, Ui.INK, 52, this::home);
    }

    private void step(String title, String about, boolean done, String act, Runnable run) {
        LinearLayout c = u.card(u.page, title + (done ? "  ✓" : ""));
        if (done) { u.bold(u.text(c, "已打开", 15, Ui.TEAL)); return; }
        u.text(c, about, 15, Ui.INK);
        u.button(c, act, Ui.TEAL, Ui.WHITE, 50, run);
    }

    private void go(Intent i) {
        try { startActivity(i); } catch (RuntimeException e) { u.toast("这台手机没有这个页面，请在系统设置里手动打开"); }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (screen.equals("wizard")) wizard(); }

    /** 家长登录用：管理中会先放行 10 分钟。 */
    private void login() {
        if (Store.guard(this)) { Store.pause(this, 10); Policy.apply(this); }
        Intent i = getPackageManager().getLaunchIntentForPackage(Policy.DEEPSEEK);
        if (i == null) { u.toast("还没有安装，正在打开应用商店"); i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Policy.DEEPSEEK)); }
        go(i);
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
            if (Store.wizard(this)) wizard(); else settings();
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
                try { startActivity(new Intent(Policy.canCall(this) ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", x[1], null))); }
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
        if (Store.open(this, "search")) tile[n++] = u.tile("find", Ui.BLUE, "查资料", "有问题就问 AI", () -> deepseek("search"));
        if (Store.open(this, "practice")) tile[n++] = u.tile("pen", Ui.ORANGE, "年级练习", Store.grade(this) + " 年级", this::practice);
        if (Store.open(this, "pedia")) tile[n++] = u.tile("globe", Ui.GREEN, "斑马百科", "看世界，学科学", this::pedia);
        if (Store.open(this, "class")) tile[n++] = u.tile("board", Ui.ROSE, "AI 课堂", "一对一慢慢讲", () -> deepseek("class"));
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

    // ---------- 直接打开家长登录好的 DeepSeek ----------
    private void deepseek(String mode) {
        boolean search = mode.equals("search");
        page("study-ai", search ? "查资料" : "AI 课堂", "用 DeepSeek，家长已经登录好", true);
        u.hero(u.page, search ? "find" : "board", search ? Ui.BLUE : Ui.ROSE, search ? "想知道什么？" : "今天想学什么？", "点下面的按钮进入 DeepSeek，学习时间到会自动回来。");
        u.button(u.page, "打开 DeepSeek", Ui.TEAL, Ui.WHITE, 64, () -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(Policy.DEEPSEEK);
            if (i == null) { u.toast("还没有安装 DeepSeek，请家长先装好"); return; }
            String say = "我是小学" + Store.grade(this) + "年级的学生，请用我听得懂的话，" + (search
                    ? "简短地回答。遇到作业题只给思路，不要直接给答案。我的问题是："
                    : "一步一步给我上课。每次只讲一小步，再问我一个小问题。我想学：");
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("开头", say));
            Policy.apply(this);
            startActivity(i);
            u.toast("开头的话已复制，长按输入框就能粘贴");
        });
        u.text(u.page, "AI 也会答错，重要的内容请和家长或老师确认。不要告诉它姓名、地址和学校。", 14, Ui.GREY);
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

        LinearLayout d = u.card(u.page, "DeepSeek（查资料、AI 课堂）");
        u.text(d, "由家长登录一次就行，不用填密钥。孩子的提问会发送给 DeepSeek，记录在登录的账号里，家长在自己手机上登录同一账号就能看到。", 15, Ui.INK);
        u.button(d, "打开 DeepSeek 登录", Ui.TEAL, Ui.WHITE, 52, this::login);
        if (Store.guard(this)) {
            LinearLayout g = u.card(u.page, "暂停管理");
            u.text(g, "家长要用系统设置或装软件时，先放行 10 分钟，到时自动恢复。", 15, Ui.INK);
            u.button(g, "放行 10 分钟", Ui.WHITE, Ui.INK, 48, () -> { Store.pause(this, 10); Policy.apply(this); u.toast("已放行 10 分钟"); go(new Intent(Settings.ACTION_SETTINGS)); });
            u.button(g, "检查管理开关", Ui.WHITE, Ui.INK, 48, this::repair);
        } else if (!Policy.isOwner(this)) u.button(u.page, "接管这台手机", Ui.TEAL, Ui.WHITE, 56, () -> { Store.setWizard(this, true); wizard(); });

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
        boolean owner = Policy.isOwner(this), managed = owner || Store.guard(this);
        LinearLayout a = u.card(u.page, "卸载以后");
        u.text(a, "• 所有禁止规则都会取消，手机恢复普通状态\n• 这台手机里的设置和学习记录会删除"
                + (owner ? "\n• 以后要再用，需要重新用电脑设置" : ""), 16, Ui.INK);
        if (!managed) u.text(a, "现在是体验模式，没有接管手机，所以系统设置里也能直接卸载。接管后，要在这里输密码卸载。", 14, Ui.GREY);
        EditText pin = u.pin(u.card(u.page, "家长密码"), "请不要让孩子看到");
        pin.setTextSize(24);
        u.button(u.page, "确认卸载", Ui.RED, Ui.WHITE, 60, () -> {
            if (!check(pin)) return;
            free();
            // 系统撤销“设备管理”需要一点时间，稍等再弹出卸载确认
            ui.postDelayed(() -> go(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", getPackageName(), null))), 1_200);
        });
        u.button(u.page, managed ? "只解除管理，不卸载" : "只退出体验模式", Ui.SOFT, Ui.INK, 56, () -> {
            if (!check(pin)) return;
            free();
            if (Policy.isHome(this)) { u.toast("请选回原来的桌面"); go(new Intent(Settings.ACTION_HOME_SETTINGS)); }
        });
        u.button(u.page, "不卸载了", Ui.SOFT, Ui.INK, 56, this::home);
    }

    /** 撤掉所有控制。之后系统才允许卸载。 */
    private void free() {
        Policy.stopLearning(this);
        if (Policy.isOwner(this)) {
            try { stopLockTask(); } catch (RuntimeException ignored) { }
            Policy.release(this);
        }
        Store.setGuard(this, false);
        if (Policy.isAdmin(this)) Policy.dpm(this).removeActiveAdmin(Policy.admin(this));
        if (Guard.instance != null) Guard.instance.disableSelf();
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
