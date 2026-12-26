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

@Mapper
public interface PendingQaMapper {

    @Insert("insert into t_pending_qa(tenant_id, kb_id, question, answer, source_feedback_id, status) " +
            "values(#{tenantId}, #{kbId}, #{question}, #{answer}, #{sourceFeedbackId}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PendingQa qa);

    @Select("select * from t_pending_qa where id = #{id} and tenant_id = #{tenantId}")
    PendingQa findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select * from t_pending_qa where source_feedback_id = #{feedbackId} and tenant_id = #{tenantId} limit 1")
    PendingQa findByFeedbackId(@Param("feedbackId") Long feedbackId, @Param("tenantId") Long tenantId);

    @Select("<script>" +
            "select * from t_pending_qa where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "order by id desc limit #{offset}, #{size}" +
            "</script>")
    List<PendingQa> list(@Param("tenantId") Long tenantId, @Param("status") String status,
                         @Param("offset") int offset, @Param("size") int size);

    @Select("<script>" +
            "select count(*) from t_pending_qa where tenant_id = #{tenantId} " +
            "<if test=\"status != null and status != ''\">and status = #{status} </if>" +
            "</script>")
    long count(@Param("tenantId") Long tenantId, @Param("status") String status);

    @Update("update t_pending_qa set question = #{question}, answer = #{answer}, kb_id = #{kbId}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int updateContent(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("question") String question,
                      @Param("answer") String answer, @Param("kbId") Long kbId);

    @Update("update t_pending_qa set status = #{status}, updated_at = now() where id = #{id} and tenant_id = #{tenantId}")
    int updateStatus(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("status") String status);

    @Update("update t_pending_qa set status = 'CONVERTED', kb_id = #{kbId}, converted_doc_id = #{docId}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int markConverted(@Param("id") Long id, @Param("tenantId") Long tenantId, @Param("kbId") Long kbId, @Param("docId") Long docId);

    @Select("select status, count(*) as cnt from t_pending_qa where tenant_id = #{tenantId} group by status")
    List<Map<String, Object>> countByStatus(Long tenantId);
}
