package com.knowact.auth.mapper;

import com.knowact.auth.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * t_user 表的数据访问接口（MyBatis 注解 SQL，无需写 XML）。
 * @Mapper 让 MyBatis 为该接口生成代理实现；方法名和 SQL 一一对应。
 * #{xxx} 是 MyBatis 的参数占位符，会被替换成预编译参数（可防止 SQL 注入）。
 */
@Mapper
public interface UserMapper {

    /** 按用户名查用户（登录、注册查重时使用） */
    @Select("select * from t_user where username = #{username} limit 1")
    User findByUsername(String username);

    /** 按主键查用户（/api/auth/me 时使用） */
    @Select("select * from t_user where id = #{id}")
    User findById(Long id);

    /** 查询某个租户下的全部用户，按 id 升序（工单分配选客服时使用） */
    @Select("select * from t_user where tenant_id = #{tenantId} order by id")
    List<User> listByTenant(Long tenantId);

    /**
     * 新增用户，status 固定写 1（正常）。
     * @Options(useGeneratedKeys = true, keyProperty = "id") 表示：
     * 插入后把数据库自增生成的主键 id 回填到入参 User 对象的 id 字段上，
     * 这样调用方插入完就能拿到 user.getId()。
     */
    @Insert("insert into t_user(tenant_id, username, password, nickname, role, status) " +
            "values(#{tenantId}, #{username}, #{password}, #{nickname}, #{role}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);
}
