package com.knowact.ai.tool;

import com.knowact.ai.feign.BizClient;
import com.knowact.ai.feign.dto.BizCourseDTO;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 查课程/库存工具（OpenFeign → ka-biz）
 */
@Component
@RequiredArgsConstructor
public class CourseTools {

    private final BizClient bizClient;
    private final ToolSupport toolSupport;

    @Tool(name = "query_course_stock", description = "按课程名称或关键词查询课程的价格、讲师、剩余名额（库存）与是否售罄。当用户询问课程信息、还有没有名额/库存时调用。")
    public String queryCourseStock(@ToolParam(description = "课程名称或关键词，例如 Java、Python、AI Agent") String keyword, ToolContext ctx) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("keyword", keyword);
        return toolSupport.invoke("query_course_stock", ctx, args, () -> {
            String kw = keyword == null ? "" : keyword.trim();
            Result<List<BizCourseDTO>> res = bizClient.searchCourses(toolSupport.tenantId(ctx), kw);
            List<BizCourseDTO> courses = res == null || res.getData() == null ? List.of() : res.getData();
            if (courses.isEmpty()) {
                return "未找到与「" + kw + "」匹配的课程。";
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (BizCourseDTO c : courses) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", c.getName());
                m.put("teacher", c.getTeacher());
                m.put("price", c.getPrice());
                m.put("stock", c.getStock());
                m.put("status", c.getStock() != null && c.getStock() > 0 ? "有名额" : "已售罄，可登记候补");
                m.put("description", c.getDescription());
                out.add(m);
            }
            return JsonUtil.toJson(out);
        });
    }
}
