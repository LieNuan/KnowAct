package com.knowact.ai.tool;

import com.knowact.ai.feign.BizClient;
import com.knowact.ai.feign.dto.BizOrderDTO;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 查订单工具（通过 OpenFeign 调用 ka-biz 微服务）
 */
@Component
@RequiredArgsConstructor
public class OrderTools {

    private final BizClient bizClient;
    private final ToolSupport toolSupport;

    @Tool(name = "query_order", description = "根据订单号查询订单的商品、金额、状态与物流信息。当用户询问订单进度、物流、退款进度或订单详情时调用。")
    public String queryOrder(@ToolParam(description = "订单号，例如 ORD20260001") String orderNo, ToolContext ctx) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("orderNo", orderNo);
        return toolSupport.invoke("query_order", ctx, args, () -> {
            String no = orderNo == null ? "" : orderNo.trim().toUpperCase();
            Result<BizOrderDTO> res = bizClient.getOrder(toolSupport.tenantId(ctx), no);
            BizOrderDTO o = res == null ? null : res.getData();
            if (o == null) {
                return "未查询到订单 " + no + "，请确认订单号是否正确（订单号以 ORD 开头）。";
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orderNo", o.getOrderNo());
            m.put("productName", o.getProductName());
            m.put("amount", o.getAmount());
            m.put("status", o.getStatus());
            m.put("logistics", o.getLogistics() == null ? "" : o.getLogistics());
            m.put("createdAt", o.getCreatedAt() == null ? "" : o.getCreatedAt().toString());
            return JsonUtil.toJson(m);
        });
    }
}
