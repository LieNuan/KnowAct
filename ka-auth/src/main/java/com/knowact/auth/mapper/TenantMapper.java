package com.knowact.auth.mapper;

import com.knowact.auth.entity.Tenant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TenantMapper {

    @Select("select * from t_tenant where code = #{code} limit 1")
    Tenant findByCode(String code);

    @Select("select * from t_tenant where id = #{id}")
    Tenant findById(Long id);

    @Insert("insert into t_tenant(name, code, status) values(#{name}, #{code}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Tenant tenant);
}
