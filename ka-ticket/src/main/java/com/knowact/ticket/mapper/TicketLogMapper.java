package com.knowact.ticket.mapper;

import com.knowact.ticket.entity.TicketLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TicketLogMapper {

    @Insert("insert into t_ticket_log(ticket_id, action, from_status, to_status, operator_id, operator_name, remark) " +
            "values(#{ticketId}, #{action}, #{fromStatus}, #{toStatus}, #{operatorId}, #{operatorName}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketLog log);

    @Select("select * from t_ticket_log where ticket_id = #{ticketId} order by id asc")
    List<TicketLog> listByTicketId(Long ticketId);
}
