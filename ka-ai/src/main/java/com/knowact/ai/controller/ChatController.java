package com.knowact.ai.controller;

import com.knowact.ai.dto.ChatRequest;
import com.knowact.ai.service.ChatService;
import com.knowact.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * AI 问答入口：SSE 流式问答 + 用户主动转人工
 */
@RestController
@RequestMapping("/api/ai/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /** SSE 流式问答：事件依次为 meta → citations → delta* → done（或 error） */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody ChatRequest req) {
        return chatService.streamChat(req);
    }

    /** 用户点击「转人工」 */
    @PostMapping("/transfer")
    public Result<Map<String, Object>> transfer(@RequestBody Map<String, Object> body) {
        Object sid = body.get("sessionId");
        if (sid == null) {
            return Result.fail("sessionId 不能为空");
        }
        return Result.ok(chatService.transferToHuman(((Number) sid).longValue()));
    }
}
