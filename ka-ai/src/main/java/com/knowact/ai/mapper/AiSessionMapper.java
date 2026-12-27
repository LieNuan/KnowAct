package com.knowact.ai.mapper;

import com.knowact.ai.entity.AiSession;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * AI 会话表（t_ai_session）的 MyBatis Mapper
 */
@Mapper
public interface AiSessionMapper {

    @Insert("insert into t_ai_session(tenant_id, user_id, username, title, channel, message_count) " +
            "values(#{tenantId}, #{userId}, #{username}, #{title}, #{channel}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiSession session);

    @Select("select * from t_ai_session where id = #{id} and tenant_id = #{tenantId}")
    AiSession findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Update("update t_ai_session set " +
            "message_count = (select count(*) from t_ai_message where session_id = #{id}), " +
            "last_confidence = (select confidence from t_ai_message where session_id = #{id} and confidence is not null order by id desc limit 1), " +
            "updated_at = now() where id = #{id}")
    int refreshStats(Long id);

    @Select("<script>" +
            "select * from t_ai_session where tenant_id = #{tenantId} " +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (title like concat('%', #{keyword}, '%') or username like concat('%', #{keyword}, '%')) </if>" +
            "order by updated_at desc, id desc limit #{offset}, #{size}" +
            "</script>")
    List<AiSession> list(@Param("tenantId") Long tenantId, @Param("userId") Long userId,
                         @Param("keyword") String keyword, @Param("offset") int offset, @Param("size") int size);

    @Select("<script>" +
            "select count(*) from t_ai_session where tenant_id = #{tenantId} " +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (title like concat('%', #{keyword}, '%') or username like concat('%', #{keyword}, '%')) </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("userId") Long userId, @Param("keyword") String keyword);

    @Delete("delete from t_ai_session where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select count(*) from t_ai_session where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
