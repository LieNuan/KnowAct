package com.knowact.ai.mapper;

import com.knowact.ai.entity.AiToolLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * AI 工具调用日志表（t_ai_tool_log）的 MyBatis Mapper
 */
@Mapper
public interface AiToolLogMapper {

    @Insert("insert into t_ai_tool_log(tenant_id, session_id, tool_key, arguments, result, success, duration_ms) " +
            "values(#{tenantId}, #{sessionId}, #{toolKey}, #{arguments}, #{result}, #{success}, #{durationMs})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiToolLog log);

    @Select("select * from t_ai_tool_log where tenant_id = #{tenantId} order by id desc limit #{offset}, #{size}")
    List<AiToolLog> list(@Param("tenantId") Long tenantId, @Param("offset") int offset, @Param("size") int size);

    @Select("select count(*) from t_ai_tool_log where tenant_id = #{tenantId}")
    long count(Long tenantId);

    @Select("select count(*) from t_ai_tool_log where tenant_id = #{tenantId} and created_at >= curdate()")
    long countToday(Long tenantId);
}
