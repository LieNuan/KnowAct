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

/**
 * 评测运行记录表 t_eval_run 的 Mapper（注解式 SQL）
 */
@Mapper
public interface EvalRunMapper {

    /** 新增评测记录（初始状态 RUNNING），回填自增主键 */
    @Insert("insert into t_eval_run(tenant_id, dataset_id, kb_id, name, embedding_model, chunk_strategy, chunk_size, chunk_overlap, " +
            "top_k, mode, vector_weight, qa_count, status, created_by) " +
            "values(#{tenantId}, #{datasetId}, #{kbId}, #{name}, #{embeddingModel}, #{chunkStrategy}, #{chunkSize}, #{chunkOverlap}, " +
            "#{topK}, #{mode}, #{vectorWeight}, #{qaCount}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(EvalRun run);

    /** 评测完成：写入汇总指标与明细，状态改为 DONE，并清空上次失败的错误信息 */
    @Update("update t_eval_run set status = 'DONE', chunk_count = #{chunkCount}, qa_count = #{qaCount}, " +
            "recall_at_k = #{recallAtK}, hit_rate = #{hitRate}, mrr = #{mrr}, keyword_hit_rate = #{keywordHitRate}, " +
            "avg_latency_ms = #{avgLatencyMs}, detail = #{detail}, error_msg = null where id = #{id}")
    int updateDone(EvalRun run);

    /** 评测失败：状态改为 FAILED 并记录错误信息 */
    @Update("update t_eval_run set status = 'FAILED', error_msg = #{errorMsg} where id = #{id}")
    int updateFailed(@Param("id") Long id, @Param("errorMsg") String errorMsg);

    /** 按 ID + 租户查询单条评测记录 */
    @Select("select * from t_eval_run where id = #{id} and tenant_id = #{tenantId}")
    EvalRun findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 查询评测历史列表，datasetId 不为空时按评测集过滤，按 ID 倒序 */
    @Select("<script>" +
            "select * from t_eval_run where tenant_id = #{tenantId} " +
            "<if test=\"datasetId != null\">and dataset_id = #{datasetId} </if>" +
            "order by id desc" +
            "</script>")
    List<EvalRun> list(@Param("tenantId") Long tenantId, @Param("datasetId") Long datasetId);

    /** 查询租户最近 limit 条评测记录（看板统计用） */
    @Select("select * from t_eval_run where tenant_id = #{tenantId} order by id desc limit #{limit}")
    List<EvalRun> listRecent(@Param("tenantId") Long tenantId, @Param("limit") int limit);

    /** 删除评测记录（带租户条件） */
    @Delete("delete from t_eval_run where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 统计租户下的评测次数（看板用） */
    @Select("select count(*) from t_eval_run where tenant_id = #{tenantId}")
    long countByTenant(Long tenantId);
}
