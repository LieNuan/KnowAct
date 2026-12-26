package com.knowact.eval.mapper;

import com.knowact.eval.entity.EvalQa;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface EvalQaMapper {

    @Select("select * from t_eval_qa where dataset_id = #{datasetId} order by id")
    List<EvalQa> listByDataset(Long datasetId);

    @Select("select * from t_eval_qa where id = #{id} and tenant_id = #{tenantId}")
    EvalQa findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Insert("insert into t_eval_qa(dataset_id, tenant_id, question, expected_answer, expected_doc_names, expected_keywords) " +
            "values(#{datasetId}, #{tenantId}, #{question}, #{expectedAnswer}, #{expectedDocNames}, #{expectedKeywords})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalQa qa);

    @Update("update t_eval_qa set question = #{question}, expected_answer = #{expectedAnswer}, " +
            "expected_doc_names = #{expectedDocNames}, expected_keywords = #{expectedKeywords} " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int update(EvalQa qa);

    @Delete("delete from t_eval_qa where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Delete("delete from t_eval_qa where dataset_id = #{datasetId}")
    int deleteByDataset(Long datasetId);

    @Select("select count(*) from t_eval_qa where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
