package com.knowact.ticket.mapper;

import com.knowact.ticket.entity.TicketLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * t_ticket_log 表（工单流转日志）的数据访问接口。
 */
@Mapper
public interface TicketLogMapper {

    /**
     * 新增一条流转日志。
     * 插入后自增主键回填到 log.id。
     */
    @Insert("insert into t_ticket_log(ticket_id, action, from_status, to_status, operator_id, operator_name, remark) " +
            "values(#{ticketId}, #{action}, #{fromStatus}, #{toStatus}, #{operatorId}, #{operatorName}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketLog log);

    /** 查询某张工单的全部流转日志，按 id 正序（时间从早到晚，前端时间线用） */
    @Select("select * from t_ticket_log where ticket_id = #{ticketId} order by id asc")
    List<TicketLog> listByTicketId(Long ticketId);
}
