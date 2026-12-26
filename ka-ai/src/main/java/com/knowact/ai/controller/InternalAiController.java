package com.knowact.ai.controller;

import com.knowact.ai.dto.MessageContextVO;
import com.knowact.ai.service.AiSessionService;
import com.knowact.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部接口：供 ka-eval 在反馈沉淀为待补充问答时查询消息上下文
 */
@RestController
@RequiredArgsConstructor
public class InternalAiController {

    private final AiSessionService aiSessionService;

    @GetMapping("/internal/ai/message-context")
    public Result<MessageContextVO> messageContext(@RequestParam Long tenantId, @RequestParam Long messageId) {
        return Result.ok(aiSessionService.messageContext(tenantId, messageId));
    }
}
