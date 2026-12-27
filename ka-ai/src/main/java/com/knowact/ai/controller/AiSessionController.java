package com.knowact.ai.controller;

import com.knowact.ai.dto.MessageVO;
import com.knowact.ai.dto.ToolUpdateRequest;
import com.knowact.ai.entity.AiSession;
import com.knowact.ai.entity.AiTool;
import com.knowact.ai.entity.AiToolLog;
import com.knowact.ai.service.AiSessionService;
import com.knowact.common.result.PageResult;
import com.knowact.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * AI 会话管理与监控接口：会话列表/详情/删除、统计看板、工具开关、工具调用日志
 * （流式问答和转人工在 ChatController）
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiSessionController {

    private final AiSessionService aiSessionService;

    @GetMapping("/sessions")
    public Result<PageResult<AiSession>> sessions(@RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(aiSessionService.listSessions(keyword, page, size));
    }

    @GetMapping("/sessions/{id}")
    public Result<Map<String, Object>> sessionDetail(@PathVariable Long id) {
        return Result.ok(aiSessionService.getSessionDetail(id));
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<List<MessageVO>> sessionMessages(@PathVariable Long id) {
        return Result.ok(aiSessionService.listMessages(id));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        aiSessionService.deleteSession(id);
        return Result.ok();
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(aiSessionService.stats());
    }

    @GetMapping("/tools")
    public Result<List<AiTool>> tools() {
        return Result.ok(aiSessionService.listTools());
    }

    @PutMapping("/tools/{id}")
    public Result<AiTool> updateTool(@PathVariable Long id, @RequestBody ToolUpdateRequest req) {
        return Result.ok(aiSessionService.updateTool(id, req));
    }

    @GetMapping("/tools/logs")
    public Result<PageResult<AiToolLog>> toolLogs(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(aiSessionService.listToolLogs(page, size));
    }
}
