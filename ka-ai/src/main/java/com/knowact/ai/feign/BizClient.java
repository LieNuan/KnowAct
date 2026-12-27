package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.BizCourseDTO;
import com.knowact.ai.feign.dto.BizOrderDTO;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * ka-biz 微服务的 OpenFeign 客户端
 * 走的是 ka-biz 的内部接口（/internal/biz/**，不经过网关），
 * 用于工具调用查订单、查课程库存；通过 Nacos 服务名 ka-biz 做负载均衡寻址
 */
@FeignClient(name = "ka-biz")
public interface BizClient {

    /** 按订单号查询订单详情（工具 query_order 使用） */
    @GetMapping("/internal/biz/order")
    Result<BizOrderDTO> getOrder(@RequestParam("tenantId") Long tenantId, @RequestParam("orderNo") String orderNo);

    /** 按关键词搜索课程与剩余名额（工具 query_course_stock 使用） */
    @GetMapping("/internal/biz/courses")
    Result<List<BizCourseDTO>> searchCourses(@RequestParam("tenantId") Long tenantId, @RequestParam("keyword") String keyword);
}
