package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.CreateTicketReq;
import com.knowact.ai.feign.dto.TicketDTO;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * ka-ticket 微服务的 OpenFeign 客户端
 * 走 ka-ticket 的内部接口（/internal/ticket/create），
 * 用于工具 create_ticket、低置信自动兜底建单、用户点击转人工三种场景
 */
@FeignClient(name = "ka-ticket")
public interface TicketClient {

    /** 创建人工工单（显式传租户、用户、来源等信息） */
    @PostMapping("/internal/ticket/create")
    Result<TicketDTO> createTicket(@RequestBody CreateTicketReq req);
}
