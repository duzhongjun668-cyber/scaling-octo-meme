package com.gongren.child;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** 用家长自己填的密钥直接连接 DeepSeek。只适合自家使用；对外发布时密钥必须放在服务器。 */
final class Ai {
    private static final String URL_CHAT = "https://api.deepseek.com/chat/completions", MODEL = "deepseek-flash";
    private Ai() { }

    static String prompt(String mode, int grade) {
        return "你在帮助一名小学" + grade + "年级的孩子。用简短、准确、孩子听得懂的中文回答，不给网址，不推荐软件、视频或游戏。不确定就直说。"
                + "不回答不适合小学生的内容；如果孩子提到受伤、害怕、被欺负或想伤害自己，温和地请他马上告诉爸爸妈妈或老师。不索要姓名、地址、学校等个人信息。"
                + (mode.equals("search") ? "这是查资料，普通知识直接讲清楚；遇到作业题只给思路，不直接给答案。"
                : "这是一对一上课。每次只讲一小步，举一个生活例子，再问一个小问题，等孩子回答后再继续。");
    }

    static String clean(String s) { return s.replaceAll("(https?://|www\\.)[^\\s，。）)]+", "（链接已隐藏）").replace("**", ""); }

    /** 必须在后台线程调用。 */
    static String ask(String key, String mode, int grade, JSONArray messages) throws Exception {
        JSONArray all = new JSONArray().put(new JSONObject().put("role", "system").put("content", prompt(mode, grade)));
        int from = Math.max(0, messages.length() - 11);
        for (int i = from; i < messages.length(); i++) all.put(messages.opt(i));
        HttpURLConnection h = (HttpURLConnection) new URL(URL_CHAT).openConnection();
        try {
            h.setConnectTimeout(10_000);
            h.setReadTimeout(60_000);
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("Authorization", "Bearer " + key);
            h.getOutputStream().write(new JSONObject().put("model", MODEL).put("messages", all).toString().getBytes(StandardCharsets.UTF_8));
            int code = h.getResponseCode();
            if (code == 401) throw new IOException("AI 密钥不对，请家长检查");
            if (code == 402) throw new IOException("AI 账户余额不足，请家长检查");
            if (code != 200) throw new IOException("AI 暂时没有回答，请再问一次");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            try (InputStream in = h.getInputStream()) { for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n); }
            return clean(new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8))
                    .optJSONArray("choices").optJSONObject(0).optJSONObject("message").optString("content"));
        } finally { h.disconnect(); }
    }
}
