package com.knowact.biz.mapper;

import com.knowact.biz.entity.BizCourse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * t_biz_course 表（模拟课程与库存）的数据访问接口，MyBatis 注解 SQL。
 */
@Mapper
public interface BizCourseMapper {

    /**
     * 按关键词搜索课程（keyword 为空时返回该租户全部课程）。
     *
     * 这里用了 MyBatis 的 <script> + <if> 动态 SQL：
     * - <script> 标签让注解里的字符串按 XML 方式解析，才能使用 <if> 等动态标签；
     * - <if test="..."> 只有当 keyword 不为 null 且不为空串时，才会把后面的 and (...) 拼进 SQL；
     * - concat('%', #{keyword}, '%') 就是 SQL 的 %keyword% 模糊匹配；
     * - 四个字段任一包含关键词即命中（名称 / 分类 / 讲师 / 描述）。
     * @Param 给参数起名字，SQL 里才能用 #{tenantId}、#{keyword} 引用。
     */
    @Select("<script>" +
            "select * from t_biz_course where tenant_id = #{tenantId} " +
            "<if test=\"keyword != null and keyword != ''\">" +
            "and (name like concat('%', #{keyword}, '%') or category like concat('%', #{keyword}, '%') " +
            "or teacher like concat('%', #{keyword}, '%') or description like concat('%', #{keyword}, '%')) " +
            "</if>" +
            "order by id" +
            "</script>")
    List<BizCourse> search(@Param("tenantId") Long tenantId, @Param("keyword") String keyword);

    /** 按主键查课程，同样带上 tenant_id 做租户隔离 */
    @Select("select * from t_biz_course where tenant_id = #{tenantId} and id = #{id}")
    BizCourse findById(Long tenantId, Long id);
}
