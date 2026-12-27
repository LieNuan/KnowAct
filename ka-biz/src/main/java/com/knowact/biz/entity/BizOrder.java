package com.knowact.biz.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模拟订单实体，对应数据库表 t_biz_order（种子数据在 sql/init.sql）。
 * 订单数据是给 AI 工具 query_order 查询用的演示数据。
 */
@Data
public class BizOrder {
    /** 主键，自增 */
    private Long id;
    /** 订单号，如 ORD20260001 */
    private String orderNo;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 下单用户 ID */
    private Long userId;
    /** 商品名称 */
    private String productName;
    /** 订单金额；用 BigDecimal 表示金额，避免浮点数精度丢失 */
    private BigDecimal amount;
    /** 订单状态，如 已发货 / 已完成 / 待发货 / 已支付 / 退款中 */
    private String status;
    /** 物流信息描述，如“顺丰速运 SF1234567890，预计明日送达” */
    private String logistics;
    /** 下单时间 */
    private LocalDateTime createdAt;
}
