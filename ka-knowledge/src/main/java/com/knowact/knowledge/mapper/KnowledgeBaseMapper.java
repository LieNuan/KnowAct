package com.knowact.knowledge.mapper;

import com.knowact.knowledge.entity.KnowledgeBase;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface KnowledgeBaseMapper {

    @Select("select * from t_knowledge_base where tenant_id = #{tenantId} order by id desc")
    List<KnowledgeBase> listByTenant(Long tenantId);

    @Select("select * from t_knowledge_base where id = #{id} and tenant_id = #{tenantId}")
    KnowledgeBase findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Select("select * from t_knowledge_base where id = #{id}")
    KnowledgeBase findByIdInternal(Long id);

    @Insert("insert into t_knowledge_base(tenant_id, name, description, embedding_model, chunk_strategy, chunk_size, chunk_overlap, created_by) " +
            "values(#{tenantId}, #{name}, #{description}, #{embeddingModel}, #{chunkStrategy}, #{chunkSize}, #{chunkOverlap}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KnowledgeBase kb);

    @Update("update t_knowledge_base set name = #{name}, description = #{description}, embedding_model = #{embeddingModel}, " +
            "chunk_strategy = #{chunkStrategy}, chunk_size = #{chunkSize}, chunk_overlap = #{chunkOverlap}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int update(KnowledgeBase kb);

    @Update("update t_knowledge_base set " +
            "doc_count = (select count(*) from t_kb_document where kb_id = #{id}), " +
            "chunk_count = (select count(*) from t_kb_chunk where kb_id = #{id}), updated_at = now() where id = #{id}")
    int updateStats(Long id);

    @Delete("delete from t_knowledge_base where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
