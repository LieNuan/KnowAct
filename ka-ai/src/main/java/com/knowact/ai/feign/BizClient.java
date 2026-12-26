package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.BizCourseDTO;
import com.knowact.ai.feign.dto.BizOrderDTO;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "ka-biz")
public interface BizClient {

    @GetMapping("/internal/biz/order")
    Result<BizOrderDTO> getOrder(@RequestParam("tenantId") Long tenantId, @RequestParam("orderNo") String orderNo);

    @GetMapping("/internal/biz/courses")
    Result<List<BizCourseDTO>> searchCourses(@RequestParam("tenantId") Long tenantId, @RequestParam("keyword") String keyword);
}
