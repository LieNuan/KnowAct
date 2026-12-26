package com.knowact.knowledge.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 轻量分词器：
 * - 中文连续串切成二元组（bigram），单字保留单字
 * - 英文/数字按连续串转为小写单词
 * 同时服务 BM25 关键词检索与本地哈希向量
 */
public class TextTokenizer {

    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder cjk = new StringBuilder();
        StringBuilder word = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (isCjk(c)) {
                flushWord(word, tokens);
                cjk.append(c);
            } else if (Character.isLetterOrDigit(c)) {
                flushCjk(cjk, tokens);
                word.append(c);
            } else {
                flushWord(word, tokens);
                flushCjk(cjk, tokens);
            }
        }
        flushWord(word, tokens);
        flushCjk(cjk, tokens);
        return tokens;
    }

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

    private static void flushWord(StringBuilder sb, List<String> tokens) {
        if (sb.length() > 0) {
            tokens.add(sb.toString());
            sb.setLength(0);
        }
    }

    private static boolean isCjk(char c) {
        return c >= 0x4E00 && c <= 0x9FA5;
    }
}
