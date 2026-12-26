package com.knowact.ai.service;

import com.knowact.ai.dto.Citation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 回答置信度启发式评估：
 * - 工具成功执行（查订单/库存/建单等）置信度高
 * - 有知识库引用且回答实际标注了 [编号]：按最高检索得分评估
 * - 无引用、寒暄问候置信度高；无依据的泛化回答或拒答置信度低 → 触发人工兜底
 */
@Component
public class ConfidenceEvaluator {

    private static final Pattern GREETING = Pattern.compile(
            "^(你好|您好|hi|hello|嗨|在吗|早上好|下午好|晚上好|谢谢|感谢)[!！。.？?\\s]*$",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern UNKNOWN_PATTERN = Pattern.compile(
            "(抱歉|对不起|很遗憾)[^。\\n]{0,24}(无法|不能|没有|未|暂无)|" +
                    "(无法|不能)(从|为您|为您查询|回答|提供|确认|找到|查询|检索)[^。\\n]{0,16}(答案|信息|相关|确切|结果)?|" +
                    "(知识库|参考资料|资料)(中|里)?(没有|未|暂无)|" +
                    "我(暂时)?(无法|不能)回答|" +
                    "没有找到[^。\\n]{0,12}(相关|确切|有用)|" +
                    "未(能)?(查询|检索|找)到[^。\\n]{0,12}(相关|订单|课程|信息|记录)");

    public boolean isGreeting(String question) {
        return question != null && GREETING.matcher(question.trim()).matches();
    }

    public boolean looksUnknown(String answer) {
        if (answer == null || answer.isBlank()) {
            return true;
        }
        return UNKNOWN_PATTERN.matcher(answer).find();
    }

    public double evaluate(String question, String answer, List<Citation> citations, boolean toolSuccess, boolean hasUsedCitation) {
        if (toolSuccess) {
            return 0.92;
        }
        if (citations == null || citations.isEmpty()) {
            if (isGreeting(question)) {
                return 0.90;
            }
            if (looksUnknown(answer)) {
                return 0.25;
            }
            // 没有知识库依据的泛化回答，默认偏低，避免幻觉
            return 0.32;
        }
        double top = citations.get(0).getScore();
        double conf = 0.30 + 0.62 * Math.min(1.0, Math.max(0.0, top)) + (hasUsedCitation ? 0.06 : 0.0);
        if (looksUnknown(answer)) {
            conf -= 0.25;
        }
        conf = Math.max(0.10, Math.min(0.96, conf));
        return Math.round(conf * 10000.0) / 10000.0;
    }
}
