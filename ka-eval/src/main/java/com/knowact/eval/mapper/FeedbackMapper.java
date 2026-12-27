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

/**
 * 用户反馈表 t_feedback 的 Mapper（注解式 SQL）
 */
@Mapper
public interface FeedbackMapper {

    /**
     * 新增或覆盖反馈：依赖 (message_id, user_id) 唯一键，重复提交时更新内容并把状态重置为 NEW
     */
    @Insert("insert into t_feedback(tenant_id, message_id, session_id, user_id, username, type, reason, comment, corrected_answer, question, answer, status) " +
            "values(#{tenantId}, #{messageId}, #{sessionId}, #{userId}, #{username}, #{type}, #{reason}, #{comment}, #{correctedAnswer}, #{question}, #{answer}, #{status}) " +
            "on duplicate key update type = values(type), reason = values(reason), comment = values(comment), " +
            "corrected_answer = values(corrected_answer), question = values(question), answer = values(answer), status = 'NEW', updated_at = now()")
    int upsert(Feedback feedback);

    /** 按消息 ID + 用户 ID 查询反馈（提交后回读用） */
    @Select("select * from t_feedback where message_id = #{messageId} and user_id = #{userId} limit 1")
    Feedback findByMessageAndUser(@Param("messageId") Long messageId, @Param("userId") Long userId);

    /** 按 ID + 租户查询单条反馈 */
    @Select("select * from t_feedback where id = #{id} and tenant_id = #{tenantId}")
    Feedback findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 分页查询反馈列表，type / status 为空时不作为过滤条件，按 ID 倒序 */
    @Select("<script>" +
            "select * from t_feedback where tenant_id = #{tenantId} " +
            "<if test=\"type != null and type != ''\">and type = #{type} </if>" +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<Feedback> list(@Param("tenantId") Long tenantId, @Param("type") String type, @Param("status") String status,
                        @Param("offset") int offset, @Param("size") int size);

    /** 统计符合条件的反馈总数（分页用，条件与 list 保持一致） */
    @Select("<script>" +
            "select count(*) from t_feedback where tenant_id = #{tenantId} " +
            "<if test=\"type != null and type != ''\">and type = #{type} </if>" +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("type") String type, @Param("status") String status);

    /** 更新反馈状态（NEW / PROMOTED / IGNORED）并刷新更新时间 */
    @Update("update t_feedback set status = #{status}, updated_at = now() where id = #{id} and tenant_id = #{tenantId}")
    int updateStatus(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("status") String status);

    /** 按类型分组统计反馈数量（看板用），每行包含 type 和 cnt 两列 */
    @Select("select type, count(*) as cnt from t_feedback where tenant_id = #{tenantId} group by type")
    List<Map<String, Object>> countByType(Long tenantId);

    /** 按天统计 since 之后的赞/踩数量（看板趋势图用），每行包含 d、up_cnt、down_cnt 三列 */
    @Select("select date_format(created_at, '%Y-%m-%d') as d, " +
            "sum(case when type = 'UP' then 1 else 0 end) as up_cnt, " +
            "sum(case when type = 'DOWN' then 1 else 0 end) as down_cnt " +
            "from t_feedback where tenant_id = #{tenantId} and created_at >= #{since} " +
            "group by date_format(created_at, '%Y-%m-%d') order by d")
    List<Map<String, Object>> dailyTrend(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);
}
