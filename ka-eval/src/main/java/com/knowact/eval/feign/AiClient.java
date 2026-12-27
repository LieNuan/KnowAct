package com.knowact.eval.feign;

import com.knowact.common.result.Result;
import com.knowact.eval.feign.dto.MessageContextDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调用 ka-ai 服务的 Feign 客户端（内部接口，不走网关）。
 * 目前只用于提交反馈时按消息 ID 回查原始问答上下文。
 */
@FeignClient(name = "ka-ai")
public interface AiClient {

    /** 按租户和消息 ID 查询该条 AI 消息的会话、问题、答案等上下文 */
    @GetMapping("/internal/ai/message-context")
    Result<MessageContextDTO> messageContext(@RequestParam("tenantId") Long tenantId, @RequestParam("messageId") Long messageId);
}
