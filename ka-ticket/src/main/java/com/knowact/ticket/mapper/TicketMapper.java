package com.knowact.ticket.mapper;

import com.knowact.ticket.entity.Ticket;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface TicketMapper {

    @Insert("insert into t_ticket(ticket_no, tenant_id, user_id, username, session_id, message_id, source, subject, description, priority, status) " +
            "values(#{ticketNo}, #{tenantId}, #{userId}, #{username}, #{sessionId}, #{messageId}, #{source}, #{subject}, #{description}, #{priority}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Ticket ticket);

    @Select("select * from t_ticket where id = #{id} and tenant_id = #{tenantId}")
    Ticket findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Update("update t_ticket set status = 'ASSIGNED', assignee_id = #{assigneeId}, assignee_name = #{assigneeName}, " +
            "assigned_at = now(), updated_at = now() where id = #{id} and tenant_id = #{tenantId} and status = 'CREATED'")
    int assign(@Param("id") Long id, @Param("tenantId") Long tenantId,
               @Param("assigneeId") Long assigneeId, @Param("assigneeName") String assigneeName);

    @Update("update t_ticket set status = 'PROCESSING', updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'ASSIGNED'")
    int start(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Update("update t_ticket set status = 'RESOLVED', resolution = #{resolution}, resolved_at = now(), updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'PROCESSING'")
    int resolve(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("resolution") String resolution);

    @Update("update t_ticket set status = 'CLOSED', satisfied = 1, follow_up_remark = #{remark}, closed_at = now(), updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'RESOLVED'")
    int closeByFollowUp(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("remark") String remark);

    @Update("update t_ticket set status = 'PROCESSING', satisfied = 0, follow_up_remark = #{remark}, resolution = null, " +
            "resolved_at = null, updated_at = now() where id = #{id} and tenant_id = #{tenantId} and status = 'RESOLVED'")
    int reopenByFollowUp(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("remark") String remark);

    @Select("<script>" +
            "select * from t_ticket where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (ticket_no like concat('%', #{keyword}, '%') or subject like concat('%', #{keyword}, '%')) </if>" +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<Ticket> list(@Param("tenantId") Long tenantId, @Param("status") String status, @Param("keyword") String keyword,
                      @Param("userId") Long userId, @Param("offset") int offset, @Param("size") int size);

    @Select("<script>" +
            "select count(*) from t_ticket where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (ticket_no like concat('%', #{keyword}, '%') or subject like concat('%', #{keyword}, '%')) </if>" +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("status") String status, @Param("keyword") String keyword,
               @Param("userId") Long userId);

    @Select("select status, count(*) as cnt from t_ticket where tenant_id = #{tenantId} group by status")
    List<Map<String, Object>> countByStatus(@Param("tenantId") Long tenantId);
}
