package com.knowact.ticket.statemachine;

public enum TicketAction {
    CREATE("创建"),
    ASSIGN("分配"),
    START("开始处理"),
    RESOLVE("处理完成"),
    FOLLOW_UP("回访");

    private final String label;

    TicketAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
