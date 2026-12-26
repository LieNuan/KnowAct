package com.knowact.biz.controller;

import com.knowact.biz.entity.BizCourse;
import com.knowact.biz.entity.BizOrder;
import com.knowact.biz.mapper.BizCourseMapper;
import com.knowact.biz.mapper.BizOrderMapper;
import com.knowact.common.context.UserContext;
import com.knowact.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部业务数据接口（供 ka-ai 工具调用 / 网关未暴露 /internal/**）
 */
@RestController
@RequiredArgsConstructor
public class BizController {

    private final BizOrderMapper orderMapper;
    private final BizCourseMapper courseMapper;

    @GetMapping("/internal/biz/order")
    public Result<BizOrder> getOrder(@RequestParam Long tenantId, @RequestParam String orderNo) {
        return Result.ok(orderMapper.findByOrderNo(tenantId, orderNo));
    }

    @GetMapping("/internal/biz/orders")
    public Result<List<BizOrder>> listOrders(@RequestParam Long tenantId, @RequestParam(required = false) Long userId) {
        return Result.ok(userId == null ? orderMapper.listByTenant(tenantId) : orderMapper.listByUser(tenantId, userId));
    }

    @GetMapping("/internal/biz/courses")
    public Result<List<BizCourse>> searchCourses(@RequestParam Long tenantId, @RequestParam(required = false) String keyword) {
        return Result.ok(courseMapper.search(tenantId, keyword));
    }

    @GetMapping("/api/biz/orders")
    public Result<List<BizOrder>> myOrders() {
        return Result.ok(orderMapper.listByTenant(UserContext.tenantId()));
    }

    @GetMapping("/api/biz/courses")
    public Result<List<BizCourse>> courses() {
        return Result.ok(courseMapper.search(UserContext.tenantId(), null));
    }
}
