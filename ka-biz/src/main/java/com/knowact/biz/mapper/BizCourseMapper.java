package com.knowact.biz.mapper;

import com.knowact.biz.entity.BizCourse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface BizCourseMapper {

    @Select("<script>" +
            "select * from t_biz_course where tenant_id = #{tenantId} " +
            "<if test=\"keyword != null and keyword != ''\">" +
            "and (name like concat('%', #{keyword}, '%') or category like concat('%', #{keyword}, '%') " +
            "or teacher like concat('%', #{keyword}, '%') or description like concat('%', #{keyword}, '%')) " +
            "</if>" +
            "order by id" +
            "</script>")
    List<BizCourse> search(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    @Select("select * from t_biz_course where tenant_id = #{tenantId} and id = #{id}")
    BizCourse findById(Long tenantId, Long id);
}
