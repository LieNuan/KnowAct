package com.knowact.knowledge.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 轻量分词器（不依赖第三方分词库）：
 * - 中文连续串切成二元组（bigram），例如“退货期限” -> 退货、货期、期限；单字保留单字
 * - 英文/数字按连续串转为小写单词，例如 "SF123" -> "sf123"
 * 同时服务 BM25 关键词检索。
 */
public class TextTokenizer {

    /**
     * 把文本切成词元列表。
     * 实现思路：遍历每个字符，中文和英文数字分别攒到两个 StringBuilder 里，
     * 遇到字符类型切换或标点符号时，把攒好的部分“刷出”成词元。
     */
    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        // 统一转小写，英文检索不区分大小写
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder cjk = new StringBuilder();   // 正在累积的中文串
        StringBuilder word = new StringBuilder();  // 正在累积的英文/数字串
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (isCjk(c)) {
                flushWord(word, tokens); // 遇到中文，先把英文串刷出
                cjk.append(c);
            } else if (Character.isLetterOrDigit(c)) {
                flushCjk(cjk, tokens);   // 遇到英文/数字，先把中文串刷出
                word.append(c);
            } else {
                // 标点、空格等分隔符：两边都刷出
                flushWord(word, tokens);
                flushCjk(cjk, tokens);
            }
        }
        // 循环结束后别忘记把最后攒的刷出
        flushWord(word, tokens);
        flushCjk(cjk, tokens);
        return tokens;
    }

    /** 把中文串刷出成词元：长度 1 保留单字，长度 ≥2 切所有相邻二元组 */
    private static void flushCjk(StringBuilder sb, List<String> tokens) {
        if (sb.length() == 0) {
            return;
        }
        if (sb.length() == 1) {
            tokens.add(sb.toString());
        } else {
            for (int i = 0; i + 1 < sb.length(); i++) {
                tokens.add(sb.substring(i, i + 2));
            }
        }
        sb.setLength(0);
    }

    /** 把英文/数字串整个作为一个词元刷出 */
    private static void flushWord(StringBuilder sb, List<String> tokens) {
        if (sb.length() > 0) {
            tokens.add(sb.toString());
            sb.setLength(0);
        }
    }

    /** 判断是否为常用汉字（Unicode 4E00~9FA5） */
    private static boolean isCjk(char c) {
        return c >= 0x4E00 && c <= 0x9FA5;
    }
}
