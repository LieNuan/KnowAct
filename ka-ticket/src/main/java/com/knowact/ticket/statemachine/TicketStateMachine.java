package com.knowact.ticket.statemachine;

import com.knowact.common.exception.BizException;

/**
 * 工单状态机：
 * CREATED --分配--> ASSIGNED --开始处理--> PROCESSING --处理完成--> RESOLVED
 * RESOLVED --回访(满意)--> CLOSED
 * RESOLVED --回访(不满意)--> PROCESSING（重新处理）
 *
 * 所有合法流转规则集中在这一个类里，Service 只负责调用 next() 拿到目标状态。
 */
public class TicketStateMachine {

    /**
     * 计算执行某个动作后工单应变成什么状态。
     *
     * @param current   当前状态
     * @param action    要执行的动作
     * @param satisfied 回访时是否满意（只有 FOLLOW_UP 动作需要，其他动作传 null 即可）
     * @return 目标状态
     * @throws BizException 当前状态不允许该动作时抛出
     */
    public static TicketStatus next(TicketStatus current, TicketAction action, Boolean satisfied) {
        switch (action) {
            case ASSIGN:
                // 只有“待分配”才能分配
                if (current == TicketStatus.CREATED) {
                    return TicketStatus.ASSIGNED;
                }
                break;
            case START:
                // 只有“已分配”才能开始处理
                if (current == TicketStatus.ASSIGNED) {
                    return TicketStatus.PROCESSING;
                }
                break;
            case RESOLVE:
                // 只有“处理中”才能处理完成
                if (current == TicketStatus.PROCESSING) {
                    return TicketStatus.RESOLVED;
                }
                break;
            case FOLLOW_UP:
                // 只有“待回访”才能回访
                if (current == TicketStatus.RESOLVED) {
                    // 回访必须明确满意或不满意
                    if (satisfied == null) {
                        throw new BizException("回访必须填写是否满意");
                    }
                    // 满意 → 关闭；不满意 → 退回处理中
                    return satisfied ? TicketStatus.CLOSED : TicketStatus.PROCESSING;
                }
                break;
            default:
                break;
        }
        // 走到这里说明当前状态不允许执行该动作，例如对“已分配”执行“处理完成”
        throw new BizException("工单状态[" + current.getLabel() + "]不允许执行[" + action.getLabel() + "]");
    }
}
