package com.knowact.eval.mapper;

import com.knowact.eval.entity.Feedback;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface FeedbackMapper {

    @Insert("insert into t_feedback(tenant_id, message_id, session_id, user_id, username, type, reason, comment, corrected_answer, question, answer, status) " +
            "values(#{tenantId}, #{messageId}, #{sessionId}, #{userId}, #{username}, #{type}, #{reason}, #{comment}, #{correctedAnswer}, #{question}, #{answer}, #{status}) " +
            "on duplicate key update type = values(type), reason = values(reason), comment = values(comment), " +
            "corrected_answer = values(corrected_answer), question = values(question), answer = values(answer), status = 'NEW', updated_at = now()")
    int upsert(Feedback feedback);

    @Select("select * from t_feedback where message_id = #{messageId} and user_id = #{userId} limit 1")
    Feedback findByMessageAndUser(@Param("messageId") Long messageId, @Param("userId") Long userId);

    @Select("select * from t_feedback where id = #{id} and tenant_id = #{tenantId}")
    Feedback findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("<script>" +
            "select * from t_feedback where tenant_id = #{tenantId} " +
            "<if test=\"type != null and type != ''\">and type = #{type} </if>" +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<Feedback> list(@Param("tenantId") Long tenantId, @Param("type") String type, @Param("status") String status,
                        @Param("offset") int offset, @Param("size") int size);

    @Select("<script>" +
            "select count(*) from t_feedback where tenant_id = #{tenantId} " +
            "<if test=\"type != null and type != ''\">and type = #{type} </if>" +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("type") String type, @Param("status") String status);

    @Update("update t_feedback set status = #{status}, updated_at = now() where id = #{id} and tenant_id = #{tenantId}")
    int updateStatus(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("status") String status);

    @Select("select type, count(*) as cnt from t_feedback where tenant_id = #{tenantId} group by type")
    List<Map<String, Object>> countByType(Long tenantId);

    @Select("select date_format(created_at, '%Y-%m-%d') as d, " +
            "sum(case when type = 'UP' then 1 else 0 end) as up_cnt, " +
            "sum(case when type = 'DOWN' then 1 else 0 end) as down_cnt " +
            "from t_feedback where tenant_id = #{tenantId} and created_at >= #{since} " +
            "group by date_format(created_at, '%Y-%m-%d') order by d")
    List<Map<String, Object>> dailyTrend(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);
}
