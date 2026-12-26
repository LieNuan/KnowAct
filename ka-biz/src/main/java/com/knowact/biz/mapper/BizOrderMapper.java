package com.knowact.biz.mapper;

import com.knowact.biz.entity.BizOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BizOrderMapper {

    @Select("select * from t_biz_order where tenant_id = #{tenantId} and order_no = #{orderNo} limit 1")
    BizOrder findByOrderNo(Long tenantId, String orderNo);

    @Select("select * from t_biz_order where tenant_id = #{tenantId} and user_id = #{userId} order by id desc")
    List<BizOrder> listByUser(Long tenantId, Long userId);

    @Select("select * from t_biz_order where tenant_id = #{tenantId} order by id desc")
    List<BizOrder> listByTenant(Long tenantId);
}
