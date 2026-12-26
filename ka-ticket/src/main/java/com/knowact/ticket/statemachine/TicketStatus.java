package com.knowact.ticket.statemachine;

/**
 * 工单状态：待分配 → 已分配 → 处理中 → 待回访 → 已关闭
 */
public enum TicketStatus {
    CREATED("待分配"),
    ASSIGNED("已分配"),
    PROCESSING("处理中"),
    RESOLVED("待回访"),
    CLOSED("已关闭");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static String labelOf(String status) {
        try {
            return valueOf(status).getLabel();
        } catch (Exception e) {
            return status;
        }
    }
}
