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
 * 业务数据接口（模拟订单与课程库存），分两组：
 * 1. /internal/biz/** —— 内部接口，不经过网关路由，只给 ka-ai 的 Function Calling 工具通过 OpenFeign 调用，
 *    租户 ID 由调用方（ka-ai）通过参数显式传入；
 * 2. /api/biz/** —— 对外接口，经过网关转发，租户 ID 从 UserContext（网关透传的请求头）中取，自动租户隔离。
 * 本服务没有 Service 层，Controller 直接调用 Mapper，是项目里最简单的服务。
 */
@RestController
@RequiredArgsConstructor // 为两个 final Mapper 生成构造方法，由 Spring 注入
public class BizController {

    private final BizOrderMapper orderMapper;
    private final BizCourseMapper courseMapper;

    /**
     * 内部接口：按订单号查询订单（AI 工具 query_order 调用）
     * 示例：GET /internal/biz/order?tenantId=1&orderNo=ORD20260001
     * 查不到时 data 为 null。
     */
    @GetMapping("/internal/biz/order")
    public Result<BizOrder> getOrder(@RequestParam Long tenantId, @RequestParam String orderNo) {
        return Result.ok(orderMapper.findByOrderNo(tenantId, orderNo));
    }

    /**
     * 内部接口：查询订单列表
     * userId 可选（required = false）：
     * - 传了 userId：只查该用户的订单（listByUser）
     * - 没传 userId：查该租户下全部订单（listByTenant）
     */
    @GetMapping("/internal/biz/orders")
    public Result<List<BizOrder>> listOrders(@RequestParam Long tenantId, @RequestParam(required = false) Long userId) {
        return Result.ok(userId == null ? orderMapper.listByTenant(tenantId) : orderMapper.listByUser(tenantId, userId));
    }

    /**
     * 内部接口：按关键词查询课程与库存（AI 工具 query_course_stock 调用）
     * keyword 可选，为空时返回该租户全部课程；非空时在名称/分类/讲师/描述里模糊匹配。
     */
    @GetMapping("/internal/biz/courses")
    public Result<List<BizCourse>> searchCourses(@RequestParam Long tenantId, @RequestParam(required = false) String keyword) {
        return Result.ok(courseMapper.search(tenantId, keyword));
    }

    /**
     * 对外接口：查询当前租户的全部订单（走网关，需要登录）
     * UserContext.tenantId() 来自网关透传的 X-Tenant-Id 请求头，所以只能看到自己租户的数据。
     */
    @GetMapping("/api/biz/orders")
    public Result<List<BizOrder>> myOrders() {
        return Result.ok(orderMapper.listByTenant(UserContext.tenantId()));
    }

    /**
     * 对外接口：查询当前租户的全部课程（走网关，需要登录）
     * 第二个参数传 null 表示不做关键词过滤。
     */
    @GetMapping("/api/biz/courses")
    public Result<List<BizCourse>> courses() {
        return Result.ok(courseMapper.search(UserContext.tenantId(), null));
    }
}
