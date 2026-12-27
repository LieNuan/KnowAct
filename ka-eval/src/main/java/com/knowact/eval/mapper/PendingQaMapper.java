package com.knowact.eval.mapper;

import com.knowact.eval.entity.PendingQa;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * 待补充问答表 t_pending_qa 的 Mapper（注解式 SQL）
 */
@Mapper
public interface PendingQaMapper {

    /** 新增待补充问答，回填自增主键 */
    @Insert("insert into t_pending_qa(tenant_id, kb_id, question, answer, source_feedback_id, status) " +
            "values(#{tenantId}, #{kbId}, #{question}, #{answer}, #{sourceFeedbackId}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PendingQa qa);

    /** 按 ID + 租户查询单条待补充问答 */
    @Select("select * from t_pending_qa where id = #{id} and tenant_id = #{tenantId}")
    PendingQa findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 按来源反馈 ID 查询待补充问答（防止同一条反馈重复沉淀） */
    @Select("select * from t_pending_qa where source_feedback_id = #{feedbackId} and tenant_id = #{tenantId} limit 1")
    PendingQa findByFeedbackId(@Param("feedbackId") Long feedbackId, @Param("tenantId") Long tenantId);

    /** 分页查询待补充问答，status 为空时不过滤，按 ID 倒序 */
    @Select("<script>" +
            "select * from t_pending_qa where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<PendingQa> list(@Param("tenantId") Long tenantId, @Param("status") String status,
                         @Param("offset") int offset, @Param("size") int size);

    /** 统计符合条件的待补充问答总数（分页用） */
    @Select("<script>" +
            "select count(*) from t_pending_qa where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("status") String status);

    /** 修改待补充问答的问题、答案和目标知识库 */
    @Update("update t_pending_qa set question = #{question}, answer = #{answer}, kb_id = #{kbId}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int updateContent(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("question") String question,
                      @Param("answer") String answer, @Param("kbId") Long kbId);

    /** 更新状态（PENDING / REJECTED 等） */
    @Update("update t_pending_qa set status = #{status}, updated_at = now() where id = #{id} and tenant_id = #{tenantId}")
    int updateStatus(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("status") String status);

    /** 审核通过入库后标记：状态改为 CONVERTED，并记录目标知识库与生成的文档 ID */
    @Update("update t_pending_qa set status = 'CONVERTED', kb_id = #{kbId}, converted_doc_id = #{docId}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int markConverted(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("kbId") Long kbId, @Param("docId") Long docId);

    /** 按状态分组统计数量（看板用），每行包含 status 和 cnt 两列 */
    @Select("select status, count(*) as cnt from t_pending_qa where tenant_id = #{tenantId} group by status")
    List<Map<String, Object>> countByStatus(Long tenantId);
}
