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

/**
 * t_ticket 表（工单）的数据访问接口。
 *
 * 关键设计——乐观更新：
 * 所有状态变更的 update 语句，where 条件里除了 id 和 tenant_id，还带了“原状态”限制
 * （如 and status = 'CREATED'）。如果两个客服同时操作同一张工单，只有一个人能更新成功
 * （返回影响行数 1），另一个人返回 0，Service 层据此提示“工单状态已变更，请刷新后重试”。
 */
@Mapper
public interface TicketMapper {

    /** 新增工单，插入后自增主键回填到 ticket.id */
    @Insert("insert into t_ticket(ticket_no, tenant_id, user_id, username, session_id, message_id, source, subject, description, priority, status) " +
            "values(#{ticketNo}, #{tenantId}, #{userId}, #{username}, #{sessionId}, #{messageId}, #{source}, #{subject}, #{description}, #{priority}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Ticket ticket);

    /** 按 id 查工单，带 tenant_id 防止跨租户查询 */
    @Select("select * from t_ticket where id = #{id} and tenant_id = #{tenantId}")
    Ticket findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /**
     * 分配工单：CREATED → ASSIGNED
     * where 里的 status = 'CREATED' 是乐观更新条件，只有当前还是“待分配”才会更新成功。
     * @return 影响行数：1 成功，0 说明状态已被别人改过
     */
    @Update("update t_ticket set status = 'ASSIGNED', assignee_id = #{assigneeId}, assignee_name = #{assigneeName}, " +
            "assigned_at = now(), updated_at = now() where id = #{id} and tenant_id = #{tenantId} and status = 'CREATED'")
    int assign(@Param("id") Long id, @Param("tenantId") Long tenantId,
               @Param("assigneeId") Long assigneeId, @Param("assigneeName") String assigneeName);

    /** 开始处理：ASSIGNED → PROCESSING（where 限定原状态为 ASSIGNED） */
    @Update("update t_ticket set status = 'PROCESSING', updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'ASSIGNED'")
    int start(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 处理完成：PROCESSING → RESOLVED，同时写入处理结果和完成时间（where 限定原状态为 PROCESSING） */
    @Update("update t_ticket set status = 'RESOLVED', resolution = #{resolution}, resolved_at = now(), updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'PROCESSING'")
    int resolve(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("resolution") String resolution);

    /** 回访满意：RESOLVED → CLOSED，satisfied=1，记录关闭时间 */
    @Update("update t_ticket set status = 'CLOSED', satisfied = 1, follow_up_remark = #{remark}, closed_at = now(), updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId} and status = 'RESOLVED'")
    int closeByFollowUp(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("remark") String remark);

    /**
     * 回访不满意：RESOLVED → PROCESSING，satisfied=0，
     * 同时清空 resolution 和 resolved_at（之前填的处理结果作废，客服需要重新处理）。
     */
    @Update("update t_ticket set status = 'PROCESSING', satisfied = 0, follow_up_remark = #{remark}, resolution = null, " +
            "resolved_at = null, updated_at = now() where id = #{id} and tenant_id = #{tenantId} and status = 'RESOLVED'")
    int reopenByFollowUp(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("remark") String remark);

    /**
     * 分页查询工单列表（动态 SQL）。
     * 三个 <if> 都是可选条件：
     * - status 非空：按状态筛选；
     * - keyword 非空：工单号或主题模糊匹配；
     * - userId 非空：只查某个用户的工单（普通用户角色时由 Service 传入自己的 userId）。
     * limit #{offset}, #{size} 是 MySQL 分页写法。
     */
    @Select("<script>" +
            "select * from t_ticket where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (ticket_no like concat('%', #{keyword}, '%') or subject like concat('%', #{keyword}, '%')) </if>" +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<Ticket> list(@Param("tenantId") Long tenantId, @Param("status") String status, @Param("keyword") String keyword,
                      @Param("userId") Long userId, @Param("offset") int offset, @Param("size") int size);

    /** 统计满足与 list 相同筛选条件的工单总数（分页返回 total 用） */
    @Select("<script>" +
            "select count(*) from t_ticket where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "<if test=\"keyword != null and keyword != ''\">and (ticket_no like concat('%', #{keyword}, '%') or subject like concat('%', #{keyword}, '%')) </if>" +
            "<if test=\"userId != null\">and user_id = #{userId} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("status") String status, @Param("keyword") String keyword,
               @Param("userId") Long userId);

    /** 按状态分组统计当前租户的工单数量：返回每行 {status, cnt} */
    @Select("select status, count(*) as cnt from t_ticket where tenant_id = #{tenantId} group by status")
    List<Map<String, Object>> countByStatus(@Param("tenantId") Long tenantId);
}
