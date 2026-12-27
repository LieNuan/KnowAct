package com.knowact.ticket.dto;

import com.knowact.ticket.entity.Ticket;
import com.knowact.ticket.entity.TicketLog;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 工单详情响应体（GET /api/ticket/{id}）：工单本身 + 流转日志列表。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketDetail {
    /** 工单信息 */
    private Ticket ticket;
    /** 流转日志，按时间正序（前端时间线展示） */
    private List<TicketLog> logs;
}
