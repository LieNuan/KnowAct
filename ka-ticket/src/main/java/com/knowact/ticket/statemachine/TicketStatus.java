package com.knowact.ticket.statemachine;

/**
 * 工单状态枚举：待分配 → 已分配 → 处理中 → 待回访 → 已关闭
 * 枚举名（如 CREATED）存进数据库 t_ticket.status，label 是给页面展示的中文名。
 */
public enum TicketStatus {
    /** 刚创建，还没人处理 */
    CREATED("待分配"),
    /** 已分配给某个客服 */
    ASSIGNED("已分配"),
    /** 客服正在处理（回访不满意时也会退回这个状态） */
    PROCESSING("处理中"),
    /** 客服已填写处理结果，等待回访确认 */
    RESOLVED("待回访"),
    /** 回访满意，工单关闭 */
    CLOSED("已关闭");

    /** 状态对应的中文名称 */
    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 把状态字符串（如 "ASSIGNED"）转成中文名（"已分配"），
     * 转换失败时原样返回，主要用于拼接错误提示。
     */
    public static String labelOf(String status) {
        try {
            return valueOf(status).getLabel();
        } catch (Exception e) {
            return status;
        }
    }
}
