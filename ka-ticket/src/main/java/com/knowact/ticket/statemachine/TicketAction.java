package com.knowact.ticket.statemachine;

/**
 * 工单动作枚举：表示对工单做了什么操作，用于状态机流转判断和流转日志记录。
 */
public enum TicketAction {
    /** 创建工单（不改变状态，只写日志） */
    CREATE("创建"),
    /** 分配处理人：CREATED → ASSIGNED */
    ASSIGN("分配"),
    /** 开始处理：ASSIGNED → PROCESSING */
    START("开始处理"),
    /** 处理完成：PROCESSING → RESOLVED */
    RESOLVE("处理完成"),
    /** 回访：RESOLVED → CLOSED（满意）/ PROCESSING（不满意） */
    FOLLOW_UP("回访");

    /** 动作对应的中文名称 */
    private final String label;

    TicketAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
