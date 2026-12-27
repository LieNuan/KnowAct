package com.knowact.biz.mapper;

import com.knowact.biz.entity.BizOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * t_biz_order 表（模拟订单）的数据访问接口，MyBatis 注解 SQL。
 * 注意：每条查询都带 tenant_id 条件，这是整个项目的租户隔离固定写法。
 */
@Mapper
public interface BizOrderMapper {

    /**
     * 按订单号查订单（同一租户内订单号唯一）
     * 用 tenant_id + order_no 一起查，防止查到别的租户的订单。
     */
    @Select("select * from t_biz_order where tenant_id = #{tenantId} and order_no = #{orderNo} limit 1")
    BizOrder findByOrderNo(Long tenantId, String orderNo);

    /** 查询某个租户下、某个用户的全部订单，按 id 倒序（最新的在前） */
    @Select("select * from t_biz_order where tenant_id = #{tenantId} and user_id = #{userId} order by id desc")
    List<BizOrder> listByUser(Long tenantId, Long userId);

    /** 查询某个租户下的全部订单，按 id 倒序 */
    @Select("select * from t_biz_order where tenant_id = #{tenantId} order by id desc")
    List<BizOrder> listByTenant(Long tenantId);
}
