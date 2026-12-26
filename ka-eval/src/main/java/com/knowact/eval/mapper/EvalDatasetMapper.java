package com.knowact.eval.mapper;

import com.knowact.eval.entity.EvalDataset;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface EvalDatasetMapper {

    @Select("<script>" +
            "select * from t_eval_dataset where tenant_id = #{tenantId} " +
            "<if test=\"kbId != null\">and kb_id = #{kbId} </if>" +
            "order by id desc" +
            "</script>")
    List<EvalDataset> list(@Param("tenantId") Long tenantId, @Param("kbId") Long kbId);

    @Select("select * from t_eval_dataset where id = #{id} and tenant_id = #{tenantId}")
    EvalDataset findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Insert("insert into t_eval_dataset(tenant_id, kb_id, name, description) values(#{tenantId}, #{kbId}, #{name}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalDataset dataset);

    @Delete("delete from t_eval_dataset where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select count(*) from t_eval_dataset where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
