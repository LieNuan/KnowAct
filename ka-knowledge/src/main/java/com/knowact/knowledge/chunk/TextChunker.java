package com.knowact.knowledge.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 文本切片器：支持 fixed / sentence / recursive / qa 四种策略。
 * 全部是静态方法，不依赖 Spring，方便预览接口和入库流程复用。
 */
public class TextChunker {

    /** 按句切分用的正则：在句末标点或换行之后切开（lookbehind 保留标点在前一句） */
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<=[。！？!?；;\\n])");
    /** QA 文档按空行分块 */
    private static final Pattern QA_BLOCK_SPLIT = Pattern.compile("\\n\\s*\\n");
    /** 递归分隔符优先级：从粗到细，最后空串表示兜底硬切 */
    private static final String[] RECURSIVE_SEPARATORS = {"\n\n", "\n", "。", "！", "？", "；", ";", "，", ",", " ", ""};

    /**
     * 统一入口：按策略把文本切成若干片段。
     *
     * @param rawText      原始文本
     * @param strategy     切片策略
     * @param chunkSize    每片目标最大字符数（最小 50）
     * @param chunkOverlap 相邻片之间重叠字符数（0 ~ size-1）
     */
    public static List<String> chunk(String rawText, ChunkStrategy strategy, int chunkSize, int chunkOverlap) {
        // 1. 先规范化文本
        String text = normalize(rawText);
        if (text.isEmpty()) {
            return List.of();
        }
        // 2. 参数兜底
        int size = Math.max(50, chunkSize);
        int overlap = Math.max(0, Math.min(chunkOverlap, size - 1));
        // 3. 按策略分发
        switch (strategy) {
            case QA:
                return chunkQa(text);
            case FIXED:
                return splitByLength(text, size, overlap);
            case SENTENCE:
                return chunkSentence(text, size, overlap);
            case RECURSIVE:
            default:
                // 递归：先按分隔符切成小片，再把小片合并到接近 size 并保留重叠
                List<String> pieces = splitRecursive(text, 0, size);
                return mergePieces(pieces, size, overlap);
        }
    }

    /** 文本规范化：统一换行符、去掉行尾空格、把 3 个以上连续换行压成 2 个、去首尾空白 */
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
            // 当前窗口 [start, start + size)
            int end = Math.min(len, start + size);
            String part = text.substring(start, end).trim();
            if (!part.isEmpty()) {
                chunks.add(part);
            }
            if (end >= len) {
                break;
            }
            // 下一窗口起点 = 当前终点 - 重叠长度；防止 overlap 过大导致原地踏步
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

    /**
     * 按句分段：先把文本拆成句子，再不断往当前块里累积句子，直到再加一句就超过 size。
     * 遇到超长单句（本身超过 size）直接硬切；块与块之间按整句回退实现重叠。
     */
    private static List<String> chunkSentence(String text, int size, int overlap) {
        // 1. 拆句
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
            // 2. 从第 i 句开始向后累积
            while (j < n) {
                String s = sentences.get(j);
                if (s.length() > size) {
                    // 单句超长：如果它是块的第一句，直接硬切；否则先结束当前块
                    if (j == i) {
                        chunks.addAll(splitByLength(s, size, overlap));
                        i = j + 1;
                        hardSplit = true;
                    }
                    break;
                }
                if (len > 0 && len + s.length() > size) {
                    break; // 再加这句就超了，当前块到此为止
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
            // 3. 句级重叠：从 j 向前回退若干句，总长度不超过 overlap，作为下一块的起点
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
            // 至少前进一句，避免死循环
            i = Math.max(i + 1, k);
        }
        return chunks;
    }

    /**
     * 递归分隔符切分：如果当前文本超过 size，就用第 sepIndex 级分隔符切开；
     * 切开的片段如果还超长，就用下一级分隔符继续递归切，直到每段不超过 size 或走到硬切。
     */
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
            // 当前分隔符切不开，换下一级分隔符
            return splitRecursive(text, sepIndex + 1, size);
        }
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            if (part.length() > size) {
                // 片段仍超长，用更细的分隔符递归切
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

    /** 硬切：不管语义，直接每 size 个字符切一段（最后兜底） */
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
                // 当前块放不下了，先输出当前块
                String emitted = cur.toString().trim();
                if (!emitted.isEmpty() && (chunks.isEmpty() || emitted.length() > overlap)) {
                    chunks.add(emitted);
                }
                // 取当前块末尾 overlap 个字符作为下一块的开头（重叠）
                String tail = tailOf(emitted, overlap);
                cur.setLength(0);
                if (!tail.isEmpty() && tail.length() + p.length() <= size) {
                    cur.append(tail);
                }
            }
            cur.append(p);
        }
        // 输出最后一块（去掉和上一块完全相同的情况）
        if (cur.length() > 0) {
            String last = cur.toString().trim();
            if (!last.isEmpty() && (chunks.isEmpty() || !chunks.get(chunks.size() - 1).equals(last))) {
                chunks.add(last);
            }
        }
        return chunks;
    }

    /** 取文本末尾最多 overlap 个字符 */
    private static String tailOf(String text, int overlap) {
        if (overlap <= 0 || text.isEmpty()) {
            return "";
        }
        return text.substring(Math.max(0, text.length() - overlap));
    }
}
