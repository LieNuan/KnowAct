package com.knowact.ai.mapper;

import com.knowact.ai.entity.AiMessage;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * AI 消息表（t_ai_message）的 MyBatis Mapper
 */
@Mapper
public interface AiMessageMapper {

    @Insert("insert into t_ai_message(session_id, tenant_id, user_id, role, content, citations, tool_calls, confidence, need_human, ticket_id, ticket_no, latency_ms) " +
            "values(#{sessionId}, #{tenantId}, #{userId}, #{role}, #{content}, #{citations}, #{toolCalls}, #{confidence}, #{needHuman}, #{ticketId}, #{ticketNo}, #{latencyMs})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiMessage message);

    @Select("select * from t_ai_message where session_id = #{sessionId} order by id asc")
    List<AiMessage> listBySession(Long sessionId);

    @Select("select * from t_ai_message where id = #{id} and tenant_id = #{tenantId}")
    AiMessage findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select * from t_ai_message where session_id = #{sessionId} order by id desc limit #{limit}")
    List<AiMessage> lastMessages(@Param("sessionId") Long sessionId, @Param("limit") int limit);

    @Select("select * from t_ai_message where session_id = #{sessionId} and role = 'USER' and id < #{beforeId} order by id desc limit 1")
    AiMessage findLastUserBefore(@Param("sessionId") Long sessionId, @Param("beforeId") Long beforeId);

    @Delete("delete from t_ai_message where session_id = #{sessionId}")
    int deleteBySession(Long sessionId);

    @Select("select count(*) from t_ai_message where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);

    @Select("select coalesce(avg(confidence), 0) from t_ai_message where tenant_id = #{tenantId} and role = 'ASSISTANT' and confidence is not null")
    double avgConfidence(Long tenantId);

    @Select("select count(*) from t_ai_message where tenant_id = #{tenantId} and role = 'ASSISTANT' and confidence < #{threshold}")
    long countLowConfidence(@Param("tenantId") Long tenantId, @Param("threshold") double threshold);

    @Select("select count(*) from t_ai_message where tenant_id = #{tenantId} and created_at >= curdate()")
    long countToday(Long tenantId);
}
