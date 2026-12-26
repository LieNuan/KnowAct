package com.knowact.auth.mapper;

import com.knowact.auth.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper {

    @Select("select * from t_user where username = #{username} limit 1")
    User findByUsername(String username);

    @Select("select * from t_user where id = #{id}")
    User findById(Long id);

    @Select("select * from t_user where tenant_id = #{tenantId} order by id")
    List<User> listByTenant(Long tenantId);

    @Insert("insert into t_user(tenant_id, username, password, nickname, role, status) " +
            "values(#{tenantId}, #{username}, #{password}, #{nickname}, #{role}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);
}
