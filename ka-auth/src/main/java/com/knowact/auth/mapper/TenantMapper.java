package com.knowact.auth.mapper;

import com.knowact.auth.entity.Tenant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

/**
 * t_tenant 表的数据访问接口（MyBatis 注解 SQL）。
 * 租户用于实现多租户隔离：每个用户都属于某个租户，业务数据都按 tenant_id 隔离。
 */
@Mapper
public interface TenantMapper {

    /** 按租户代码查租户（注册时填了 tenantCode 就调用它，如 XC / YF） */
    @Select("select * from t_tenant where code = #{code} limit 1")
    Tenant findByCode(String code);

    /** 按主键查租户（组装 UserVO 时补租户名称） */
    @Select("select * from t_tenant where id = #{id}")
    Tenant findById(Long id);

    /**
     * 新增租户，status 固定写 1（正常）。
     * 插入后自增主键会回填到 tenant.id，供紧接着插入用户时使用。
     */
    @Insert("insert into t_tenant(name, code, status) values(#{name}, #{code}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Tenant tenant);
}
