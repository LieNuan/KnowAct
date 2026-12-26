package com.knowact.ticket.dto;

import com.knowact.ticket.entity.Ticket;
import com.knowact.ticket.entity.TicketLog;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketDetail {
    private Ticket ticket;
    private List<TicketLog> logs;
}
