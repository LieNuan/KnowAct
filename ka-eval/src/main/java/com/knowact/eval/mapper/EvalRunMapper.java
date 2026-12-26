package com.knowact.eval.mapper;

import com.knowact.eval.entity.EvalRun;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface EvalRunMapper {

    @Insert("insert into t_eval_run(tenant_id, dataset_id, kb_id, name, embedding_model, chunk_strategy, chunk_size, chunk_overlap, " +
            "top_k, mode, vector_weight, qa_count, status, created_by) " +
            "values(#{tenantId}, #{datasetId}, #{kbId}, #{name}, #{embeddingModel}, #{chunkStrategy}, #{chunkSize}, #{chunkOverlap}, " +
            "#{topK}, #{mode}, #{vectorWeight}, #{qaCount}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalRun run);

    @Update("update t_eval_run set status = 'DONE', chunk_count = #{chunkCount}, qa_count = #{qaCount}, " +
            "recall_at_k = #{recallAtK}, hit_rate = #{hitRate}, mrr = #{mrr}, keyword_hit_rate = #{keywordHitRate}, " +
            "avg_latency_ms = #{avgLatencyMs}, detail = #{detail}, error_msg = null where id = #{id}")
    int updateDone(EvalRun run);

    @Update("update t_eval_run set status = 'FAILED', error_msg = #{errorMsg} where id = #{id}")
    int updateFailed(@Param("id") Long id, @Param("errorMsg") String errorMsg);

    @Select("select * from t_eval_run where id = #{id} and tenant_id = #{tenantId}")
    EvalRun findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("<script>" +
            "select * from t_eval_run where tenant_id = #{tenantId} " +
            "<if test=\"datasetId != null\">and dataset_id = #{datasetId} </if>" +
            "order by id desc" +
            "</script>")
    List<EvalRun> list(@Param("tenantId") Long tenantId, @Param("datasetId") Long datasetId);

    @Select("select * from t_eval_run where tenant_id = #{tenantId} order by id desc limit #{limit}")
    List<EvalRun> listRecent(@Param("tenantId") Long tenantId, @Param("limit") int limit);

    @Delete("delete from t_eval_run where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select count(*) from t_eval_run where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
