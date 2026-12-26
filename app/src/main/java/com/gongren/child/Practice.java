package com.gongren.child;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;
import java.util.Set;

/** 验证版只有自动出题的算术；正式版换成按教材编写、审核过的题库。 */
final class Practice {
    final String question, hint;
    final int answer;
    final List<Integer> choices;

    private Practice(String q, int a, String h, Random r) {
        question = q; answer = a; hint = h;
        Set<Integer> s = new LinkedHashSet<>();
        s.add(a);
        int[] near = {10, -10, 1, -1, 2, -2, 3, 4, 5};
        while (s.size() < 4) { int v = a + near[r.nextInt(near.length)]; if (v >= 0) s.add(v); }
        choices = new ArrayList<>(s);
        Collections.shuffle(choices, r);
    }

    static Practice next(int grade, Random r) {
        int a, b;
        switch (grade) {
            case 1:
                a = 1 + r.nextInt(18); b = 1 + r.nextInt(20 - a);
                if (r.nextBoolean()) return new Practice(a + " + " + b + " = ?", a + b, "从大的数开始往后数。", r);
                return new Practice((a + b) + " − " + b + " = ?", a, "想一想：" + b + " 加几等于 " + (a + b) + "？", r);
            case 2:
                a = 2 + r.nextInt(8); b = 2 + r.nextInt(8);
                if (r.nextBoolean()) return new Practice(a + " × " + b + " = ?", a * b, "就是 " + b + " 个 " + a + " 加起来。", r);
                return new Practice(a * b + " ÷ " + b + " = ?", a, "想一想：" + b + " 乘几等于 " + a * b + "？", r);
            case 3:
                a = 11 + r.nextInt(89); b = 2 + r.nextInt(8);
                return new Practice("一盒彩笔有 " + a + " 支，" + b + " 盒一共有多少支？", a * b, "先算 " + a / 10 * 10 + " × " + b + "，再算 " + a % 10 + " × " + b + "，最后加起来。", r);
            case 4:
                a = 11 + r.nextInt(89); b = 11 + r.nextInt(39);
                return new Practice(a + " × " + b + " = ?", a * b, "把 " + b + " 拆成 " + b / 10 * 10 + " 和 " + b % 10 + " 分别去乘。", r);
            case 5:
                a = 2 + r.nextInt(30); b = 2 + r.nextInt(8);
                return new Practice(b + "x = " + a * b + "，x 是多少？", a, "等号两边同时除以 " + b + "。", r);
            default:
                a = (1 + r.nextInt(9)) * 10; b = (1 + r.nextInt(20)) * 10;
                return new Practice(b + " 的 " + a + "% 是多少？", a * b / 100, "先求出 10% 是 " + b / 10 + "。", r);
        }
    }
}
