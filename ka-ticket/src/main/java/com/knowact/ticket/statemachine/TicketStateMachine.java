package com.knowact.ticket.statemachine;

import com.knowact.common.exception.BizException;

/**
 * 工单状态机：
 * CREATED --分配--> ASSIGNED --开始处理--> PROCESSING --处理完成--> RESOLVED
 * RESOLVED --回访(满意)--> CLOSED
 * RESOLVED --回访(不满意)--> PROCESSING（重新处理）
 */
public class TicketStateMachine {

    public static TicketStatus next(TicketStatus current, TicketAction action, Boolean satisfied) {
        switch (action) {
            case ASSIGN:
                if (current == TicketStatus.CREATED) {
                    return TicketStatus.ASSIGNED;
                }
                break;
            case START:
                if (current == TicketStatus.ASSIGNED) {
                    return TicketStatus.PROCESSING;
                }
                break;
            case RESOLVE:
                if (current == TicketStatus.PROCESSING) {
                    return TicketStatus.RESOLVED;
                }
                break;
            case FOLLOW_UP:
                if (current == TicketStatus.RESOLVED) {
                    if (satisfied == null) {
                        throw new BizException("回访必须填写是否满意");
                    }
                    return satisfied ? TicketStatus.CLOSED : TicketStatus.PROCESSING;
                }
                break;
            default:
                break;
        }
        throw new BizException("工单状态[" + current.getLabel() + "]不允许执行[" + action.getLabel() + "]");
    }
}
