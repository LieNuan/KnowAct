package com.knowact.ai.tool;

import com.knowact.ai.dto.ToolInvocation;
import com.knowact.ai.feign.dto.TicketDTO;
import lombok.Data;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 一次问答内工具调用的共享状态（通过 ToolContext 传入工具方法）
 */
@Data
public class ToolCallState {
    private final List<ToolInvocation> invocations = new CopyOnWriteArrayList<>();
    /** create_ticket 工具创建的工单，用于避免低置信兜底时重复建单 */
    private TicketDTO createdTicket;
}
