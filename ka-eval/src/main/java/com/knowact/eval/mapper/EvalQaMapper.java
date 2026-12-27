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

/**
 * 评测题目表 t_eval_qa 的 Mapper（注解式 SQL）
 */
@Mapper
public interface EvalQaMapper {

    /** 查询某个评测集下的全部题目，按 ID 升序 */
    @Select("select * from t_eval_qa where dataset_id = #{datasetId} order by id")
    List<EvalQa> listByDataset(Long datasetId);

    /** 按 ID + 租户查询单道题目 */
    @Select("select * from t_eval_qa where id = #{id} and tenant_id = #{tenantId}")
    EvalQa findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 新增题目，回填自增主键 */
    @Insert("insert into t_eval_qa(dataset_id, tenant_id, question, expected_answer, expected_doc_names, expected_keywords) " +
            "values(#{datasetId}, #{tenantId}, #{question}, #{expectedAnswer}, #{expectedDocNames}, #{expectedKeywords})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalQa qa);

    /** 更新题目内容（带租户条件） */
    @Update("update t_eval_qa set question = #{question}, expected_answer = #{expectedAnswer}, " +
            "expected_doc_names = #{expectedDocNames}, expected_keywords = #{expectedKeywords} " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int update(EvalQa qa);

    /** 删除单道题目（带租户条件） */
    @Delete("delete from t_eval_qa where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 按评测集批量删除题目（删除评测集时级联调用） */
    @Delete("delete from t_eval_qa where dataset_id = #{datasetId}")
    int deleteByDataset(Long datasetId);

    /** 统计租户下的题目总数（看板用） */
    @Select("select count(*) from t_eval_qa where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
