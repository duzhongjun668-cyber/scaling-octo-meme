package com.gongren.child;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 所有设置和记录都只保存在这台手机里。 */
final class Store {
    static final String[] FEATURES = {"practice", "search", "pedia", "class"};
    static final String[] NAMES = {"年级练习", "查资料", "斑马百科", "AI 课堂"};

    private Store() { }
    static SharedPreferences p(Context c) { return c.getSharedPreferences("gongren", Context.MODE_PRIVATE); }

    // ---- 家长设置 ----
    static JSONObject settings(Context c) {
        try { return new JSONObject(p(c).getString("settings", "{}")); } catch (JSONException e) { return new JSONObject(); }
    }
    static void setSettings(Context c, JSONObject o) { p(c).edit().putString("settings", o.toString()).commit(); }
    static void set(Context c, String key, Object value) {
        JSONObject o = settings(c);
        try { o.put(key, value); } catch (JSONException e) { throw new IllegalStateException(e); }
        setSettings(c, o);
    }
    static boolean feature(Context c, String f) { return settings(c).optBoolean("on_" + f, true); }
    static long dayLeft(Context c) { return settings(c).optInt("dailyMinutes", 60) * 60_000L - used(c); }

    // ---- 体验模式：不接管手机，所以不会禁止其他软件 ----
    static boolean trial(Context c) { return p(c).getBoolean("trial", false); }
    static void setTrial(Context c, boolean on) { p(c).edit().putBoolean("trial", on).commit(); }

    // ---- 简易接管（不恢复出厂设置）；paused 是家长输密码后的临时放行 ----
    static boolean guard(Context c) { return p(c).getBoolean("guard", false); }
    static void setGuard(Context c, boolean on) { p(c).edit().putBoolean("guard", on).putBoolean("wizard", false).putLong("pause", 0).commit(); }
    static boolean wizard(Context c) { return p(c).getBoolean("wizard", false); }
    static void setWizard(Context c, boolean on) { p(c).edit().putBoolean("wizard", on).commit(); }
    static long pauseEnd(Context c) { return p(c).getLong("pause", 0); }
    static boolean paused(Context c) { return pauseEnd(c) > System.currentTimeMillis(); }
    static void pause(Context c, int minutes) { p(c).edit().putLong("pause", minutes == 0 ? 0 : System.currentTimeMillis() + minutes * 60_000L).commit(); }

    // ---- 每天的学习记录，保留 14 天 ----
    static JSONObject log(Context c) {
        try { return new JSONObject(p(c).getString("log", "{}")); } catch (JSONException e) { return new JSONObject(); }
    }
    static int count(Context c, String day, String key) { JSONObject d = log(c).optJSONObject(day); return d == null ? 0 : d.optInt(key); }
    static void addCount(Context c, String key, int n) {
        String today = LocalDate.now().toString();
        JSONObject old = log(c), all = new JSONObject();
        try {
            for (int i = 0; i < 14; i++) {
                String d = LocalDate.now().minusDays(i).toString();
                if (old.has(d)) all.put(d, old.optJSONObject(d));
            }
            JSONObject t = all.optJSONObject(today);
            if (t == null) t = new JSONObject();
            all.put(today, t.put(key, t.optInt(key) + n));
        } catch (JSONException e) { throw new IllegalStateException(e); }
        p(c).edit().putString("log", all.toString()).commit();
    }

    static int grade(Context c) { return Math.max(1, Math.min(6, settings(c).optInt("grade", 3))); }

    static List<String[]> contacts(Context c) {
        List<String[]> out = new ArrayList<>();
        JSONArray a = settings(c).optJSONArray("contacts");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String n = o.optString("name"), t = o.optString("number").replaceAll("[^0-9+]", "");
            if (!n.isEmpty() && t.length() >= 3) out.add(new String[]{n, t});
        }
        return out;
    }

    // ---- 学习时间 ----
    static long until(Context c) { return p(c).getLong("until", 0); }
    static boolean learning(Context c) { return until(c) > System.currentTimeMillis(); }
    static void setUntil(Context c, long t, String features) { p(c).edit().putLong("until", t).putString("open", features).commit(); }
    static boolean open(Context c, String feature) {
        return learning(c) && ("," + p(c).getString("open", "") + ",").contains("," + feature + ",");
    }

    // ---- 今天已经用了多久（断网时也要守住每天上限） ----
    static long used(Context c) {
        String today = LocalDate.now().toString();
        long sum = today.equals(p(c).getString("useDay", "")) ? p(c).getLong("useSum", 0) : 0;
        long start = p(c).getLong("useStart", 0);
        if (start > 0 && today.equals(p(c).getString("useStartDay", ""))) sum += Math.max(0, Math.min(until(c), System.currentTimeMillis()) - start);
        return sum;
    }
    /** 必须在改动 until 之前调用。 */
    static void closeUse(Context c) {
        long start = p(c).getLong("useStart", 0), end = Math.min(until(c), System.currentTimeMillis());
        if (start > 0 && end > start) addCount(c, "seconds", (int) ((end - start) / 1000));
        p(c).edit().putLong("useSum", used(c)).putString("useDay", LocalDate.now().toString()).putLong("useStart", 0).commit();
    }
    static void openUse(Context c) {
        p(c).edit().putLong("useStart", System.currentTimeMillis()).putString("useStartDay", LocalDate.now().toString()).commit();
    }

    // ---- 斑马百科每天时长 ----
    static long pediaUntil(Context c) { return p(c).getLong("pediaUntil", 0); }
    static long pediaLeft(Context c) {
        String today = LocalDate.now().toString();
        long used = today.equals(p(c).getString("pediaDay", "")) ? p(c).getLong("pediaUsed", 0) : 0;
        return Math.max(0, settings(c).optInt("pediaMinutes", 20) * 60_000L - used);
    }
    static void openPedia(Context c) {
        long now = System.currentTimeMillis();
        p(c).edit().putLong("pediaStart", now).putLong("pediaUntil", Math.min(until(c), now + pediaLeft(c))).commit();
    }
    static void closePedia(Context c) {
        long end = pediaUntil(c);
        if (end == 0) return;
        String today = LocalDate.now().toString();
        long used = today.equals(p(c).getString("pediaDay", "")) ? p(c).getLong("pediaUsed", 0) : 0;
        used += Math.max(0, Math.min(end, System.currentTimeMillis()) - p(c).getLong("pediaStart", end));
        p(c).edit().putString("pediaDay", today).putLong("pediaUsed", used).putLong("pediaUntil", 0).commit();
    }

    // ---- 家长密码：只存加盐后的结果；连续错 5 次锁 1 分钟 ----
    static boolean hasPin(Context c) { return p(c).contains("pin"); }
    static void setPin(Context c, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        p(c).edit().putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP)).putString("pin", hash(pin, salt)).commit();
    }
    static long waitSeconds(Context c) { return Math.max(0, (p(c).getLong("pinLock", 0) - System.currentTimeMillis() + 999) / 1000); }
    static boolean checkPin(Context c, String pin) {
        if (waitSeconds(c) > 0 || pin.isEmpty()) return false;
        byte[] salt = Base64.decode(p(c).getString("salt", ""), Base64.NO_WRAP);
        boolean ok = MessageDigest.isEqual(hash(pin, salt).getBytes(), p(c).getString("pin", "").getBytes());
        int bad = ok ? 0 : p(c).getInt("bad", 0) + 1;
        SharedPreferences.Editor e = p(c).edit().putInt("bad", bad >= 5 ? 0 : bad);
        if (bad >= 5) e.putLong("pinLock", System.currentTimeMillis() + 60_000);
        e.commit();
        return ok;
    }
    private static String hash(String pin, byte[] salt) {
        try {
            PBEKeySpec k = new PBEKeySpec(pin.toCharArray(), salt, 60_000, 256);
            return Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(k).getEncoded(), Base64.NO_WRAP);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
