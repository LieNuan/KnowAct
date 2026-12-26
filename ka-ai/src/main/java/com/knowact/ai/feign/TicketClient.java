package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.CreateTicketReq;
import com.knowact.ai.feign.dto.TicketDTO;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "ka-ticket")
public interface TicketClient {

    @PostMapping("/internal/ticket/create")
    Result<TicketDTO> createTicket(@RequestBody CreateTicketReq req);
}
