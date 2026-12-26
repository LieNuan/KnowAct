package com.knowact.knowledge.mapper;

import com.knowact.knowledge.entity.KbDocument;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface KbDocumentMapper {

    String COLUMNS = "id, kb_id, tenant_id, name, file_type, file_path, file_size, strategy, chunk_size, chunk_overlap, " +
            "status, error_msg, char_count, chunk_count, created_by, created_at, updated_at";

    @Select("select " + COLUMNS + " from t_kb_document where kb_id = #{kbId} and tenant_id = #{tenantId} order by id desc")
    List<KbDocument> listByKb(@Param("kbId") Long kbId, @Param("tenantId") Long tenantId);

    @Select("select " + COLUMNS + " from t_kb_document where id = #{id} and tenant_id = #{tenantId}")
    KbDocument findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select * from t_kb_document where id = #{id}")
    KbDocument findByIdInternal(Long id);

    /** 评测重建索引时读取知识库全部文档（含全文） */
    @Select("select * from t_kb_document where kb_id = #{kbId} and tenant_id = #{tenantId} order by id")
    List<KbDocument> listForIndex(@Param("kbId") Long kbId, @Param("tenantId") Long tenantId);

    @Insert("insert into t_kb_document(kb_id, tenant_id, name, file_type, file_path, file_size, content, char_count, strategy, chunk_size, chunk_overlap, status, created_by) " +
            "values(#{kbId}, #{tenantId}, #{name}, #{fileType}, #{filePath}, #{fileSize}, #{content}, ifnull(#{charCount}, 0), #{strategy}, #{chunkSize}, #{chunkOverlap}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KbDocument doc);

    @Update("update t_kb_document set status = #{status}, error_msg = #{errorMsg}, updated_at = now() where id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("errorMsg") String errorMsg);

    @Update("update t_kb_document set content = #{content}, char_count = #{charCount}, status = 'PARSING', updated_at = now() where id = #{id}")
    int updateContent(@Param("id") Long id, @Param("content") String content, @Param("charCount") Integer charCount);

    @Update("update t_kb_document set status = #{status}, error_msg = #{errorMsg}, chunk_count = #{chunkCount}, updated_at = now() where id = #{id}")
    int updateResult(@Param("id") Long id, @Param("status") String status, @Param("errorMsg") String errorMsg, @Param("chunkCount") Integer chunkCount);

    @Delete("delete from t_kb_document where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Delete("delete from t_kb_document where kb_id = #{kbId}")
    int deleteByKbId(Long kbId);

    @Select("select count(*) from t_kb_document where kb_id = #{kbId}")
    int countByKbId(Long kbId);

    @Select("select count(*) from t_kb_document where kb_id = #{kbId} and name = #{name}")
    int countByKbAndName(@Param("kbId") Long kbId, @Param("name") String name);
}
