package com.knowact.knowledge.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 文本切片器：支持 fixed / sentence / recursive / qa 四种策略
 */
public class TextChunker {

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[。！？!?；;\\n])");
    private static final Pattern QA_BLOCK_SPLIT = Pattern.compile("\\n\\s*\\n");
    private static final String[] RECURSIVE_SEPARATORS = {"\n\n", "\n", "。", "！", "？", "；", ";", "，", ",", " ", ""};

    public static List<String> chunk(String rawText, ChunkStrategy strategy, int chunkSize, int chunkOverlap) {
        String text = normalize(rawText);
        if (text.isEmpty()) {
            return List.of();
        }
        int size = Math.max(50, chunkSize);
        int overlap = Math.max(0, Math.min(chunkOverlap, size - 1));
        switch (strategy) {
            case QA:
                return chunkQa(text);
            case FIXED:
                return splitByLength(text, size, overlap);
            case SENTENCE:
                return chunkSentence(text, size, overlap);
            case RECURSIVE:
            default:
                List<String> pieces = splitRecursive(text, 0, size);
                return mergePieces(pieces, size, overlap);
        }
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replace("\r\n", "\n").replace("\r", "\n");
        text = text.replaceAll("[ \\t]+\\n", "\n");
        text = text.replaceAll("\\n{3,}", "\n\n");
        return text.trim();
    }

    /** 固定长度分段：按字符滑动窗口，带重叠 */
    private static List<String> splitByLength(String text, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        int len = text.length();
        int start = 0;
        while (start < len) {
            int end = Math.min(len, start + size);
            String part = text.substring(start, end).trim();
            if (!part.isEmpty()) {
                chunks.add(part);
            }
            if (end >= len) {
                break;
            }
            int next = end - overlap;
            if (next <= start) {
                next = end;
            }
            start = next;
        }
        return chunks;
    }

    /** QA 问答对：按空行分块，每个问答对为一片 */
    private static List<String> chunkQa(String text) {
        List<String> chunks = new ArrayList<>();
        for (String block : QA_BLOCK_SPLIT.split(text)) {
            String b = block.trim();
            if (!b.isEmpty()) {
                chunks.add(b);
            }
        }
        if (chunks.isEmpty()) {
            chunks.add(text);
        }
        return chunks;
    }

    /** 按句分段：句子累积到 chunkSize，超长单句硬切，句级重叠 */
    private static List<String> chunkSentence(String text, int size, int overlap) {
        List<String> sentences = new ArrayList<>();
        for (String s : SENTENCE_SPLIT.split(text)) {
            String t = s.trim();
            if (!t.isEmpty()) {
                sentences.add(t);
            }
        }
        List<String> chunks = new ArrayList<>();
        int n = sentences.size();
        int i = 0;
        while (i < n) {
            int j = i;
            int len = 0;
            StringBuilder sb = new StringBuilder();
            boolean hardSplit = false;
            while (j < n) {
                String s = sentences.get(j);
                if (s.length() > size) {
                    if (j == i) {
                        chunks.addAll(splitByLength(s, size, overlap));
                        i = j + 1;
                        hardSplit = true;
                    }
                    break;
                }
                if (len > 0 && len + s.length() > size) {
                    break;
                }
                sb.append(s);
                len += s.length();
                j++;
            }
            if (hardSplit) {
                continue;
            }
            String chunk = sb.toString().trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            if (j >= n) {
                break;
            }
            // 从已输出片段尾部回退若干句作为重叠
            int k = j;
            int ov = 0;
            while (k > i) {
                int sl = sentences.get(k - 1).length();
                if (ov + sl > overlap) {
                    break;
                }
                ov += sl;
                k--;
            }
            i = Math.max(i + 1, k);
        }
        return chunks;
    }

    /** 递归分隔符：按优先级逐级切分，直到每段不超过 size */
    private static List<String> splitRecursive(String text, int sepIndex, int size) {
        if (text.length() <= size) {
            List<String> single = new ArrayList<>();
            single.add(text);
            return single;
        }
        if (sepIndex >= RECURSIVE_SEPARATORS.length - 1) {
            return hardSplit(text, size);
        }
        String sep = RECURSIVE_SEPARATORS[sepIndex];
        if (sep.isEmpty()) {
            return hardSplit(text, size);
        }
        List<String> parts = splitKeepSeparator(text, sep);
        if (parts.size() <= 1) {
            return splitRecursive(text, sepIndex + 1, size);
        }
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            if (part.length() > size) {
                result.addAll(splitRecursive(part, sepIndex + 1, size));
            } else {
                result.add(part);
            }
        }
        return result;
    }

    /** 切分并保留分隔符（分隔符附在前一段末尾） */
    private static List<String> splitKeepSeparator(String text, String sep) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        int idx;
        while ((idx = text.indexOf(sep, start)) >= 0) {
            int end = idx + sep.length();
            parts.add(text.substring(start, end));
            start = end;
        }
        if (start < text.length()) {
            parts.add(text.substring(start));
        }
        return parts;
    }

    private static List<String> hardSplit(String text, int size) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < text.length(); i += size) {
            String p = text.substring(i, Math.min(text.length(), i + size)).trim();
            if (!p.isEmpty()) {
                parts.add(p);
            }
        }
        return parts;
    }

    /** 将小片段合并为不超过 size 的块，并在相邻块间保留 overlap 字符重叠 */
    private static List<String> mergePieces(List<String> pieces, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String p : pieces) {
            if (p.isBlank()) {
                continue;
            }
            if (cur.length() > 0 && cur.length() + p.length() > size) {
                String emitted = cur.toString().trim();
                if (!emitted.isEmpty() && (chunks.isEmpty() || emitted.length() > overlap)) {
                    chunks.add(emitted);
                }
                String tail = tailOf(emitted, overlap);
                cur.setLength(0);
                if (!tail.isEmpty() && tail.length() + p.length() <= size) {
                    cur.append(tail);
                }
            }
            cur.append(p);
        }
        if (cur.length() > 0) {
            String last = cur.toString().trim();
            if (!last.isEmpty() && (chunks.isEmpty() || !chunks.get(chunks.size() - 1).equals(last))) {
                chunks.add(last);
            }
        }
        return chunks;
    }

    private static String tailOf(String text, int overlap) {
        if (overlap <= 0 || text.isEmpty()) {
            return "";
        }
        return text.substring(Math.max(0, text.length() - overlap));
    }
}
