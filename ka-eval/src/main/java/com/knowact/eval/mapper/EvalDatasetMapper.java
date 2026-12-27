package com.knowact.eval.mapper;

import com.knowact.eval.entity.EvalDataset;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 评测集表 t_eval_dataset 的 Mapper（注解式 SQL）
 */
@Mapper
public interface EvalDatasetMapper {

    /** 查询租户下的评测集，kbId 不为空时追加知识库过滤条件，按 ID 倒序 */
    @Select("<script>" +
            "select * from t_eval_dataset where tenant_id = #{tenantId} " +
            "<if test=\"kbId != null\">and kb_id = #{kbId} </if>" +
            "order by id desc" +
            "</script>")
    List<EvalDataset> list(@Param("tenantId") Long tenantId, @Param("kbId") Long kbId);

    /** 按 ID + 租户查询单个评测集 */
    @Select("select * from t_eval_dataset where id = #{id} and tenant_id = #{tenantId}")
    EvalDataset findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 新增评测集，并把数据库自增主键回填到实体的 id 字段 */
    @Insert("insert into t_eval_dataset(tenant_id, kb_id, name, description) values(#{tenantId}, #{kbId}, #{name}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalDataset dataset);

    /** 删除评测集（带租户条件） */
    @Delete("delete from t_eval_dataset where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 统计租户下的评测集总数（看板用） */
    @Select("select count(*) from t_eval_dataset where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
