package com.knowact.eval.feign;

import com.knowact.common.result.Result;
import com.knowact.eval.feign.dto.MessageContextDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "ka-ai")
public interface AiClient {

    @GetMapping("/internal/ai/message-context")
    Result<MessageContextDTO> messageContext(@RequestParam("tenantId") Long tenantId, @RequestParam("messageId") Long messageId);
}
