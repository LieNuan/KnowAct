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

/**
 * t_knowledge_base 表（知识库）的数据访问接口。
 */
@Mapper
public interface KnowledgeBaseMapper {

    /** 查询当前租户的全部知识库，按 id 倒序 */
    @Select("select * from t_knowledge_base where tenant_id = #{tenantId} order by id desc")
    List<KnowledgeBase> listByTenant(Long tenantId);

    /** 按 id + 租户查知识库（对外接口用，保证只能查到自己租户的） */
    @Select("select * from t_knowledge_base where id = #{id} and tenant_id = #{tenantId}")
    KnowledgeBase findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 按 id 查知识库，不带租户条件（内部异步线程/内部接口用，调用方已确保租户正确） */
    @Select("select * from t_knowledge_base where id = #{id}")
    KnowledgeBase findByIdInternal(Long id);

    /** 新增知识库，插入后自增主键回填到 kb.id */
    @Insert("insert into t_knowledge_base(tenant_id, name, description, embedding_model, chunk_strategy, chunk_size, chunk_overlap, created_by) " +
            "values(#{tenantId}, #{name}, #{description}, #{embeddingModel}, #{chunkStrategy}, #{chunkSize}, #{chunkOverlap}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KnowledgeBase kb);

    /** 更新知识库配置（按 id + 租户限定） */
    @Update("update t_knowledge_base set name = #{name}, description = #{description}, embedding_model = #{embeddingModel}, " +
            "chunk_strategy = #{chunkStrategy}, chunk_size = #{chunkSize}, chunk_overlap = #{chunkOverlap}, updated_at = now() " +
            "where id = #{id} and tenant_id = #{tenantId}")
    int update(KnowledgeBase kb);

    /**
     * 刷新知识库的文档数和切片数（用子查询实时统计），
     * 在文档入库完成、删除文档、删除知识库后调用。
     */
    @Update("update t_knowledge_base set " +
            "doc_count = (select count(*) from t_kb_document where kb_id = #{id}), " +
            "chunk_count = (select count(*) from t_kb_chunk where kb_id = #{id}), updated_at = now() where id = #{id}")
    int updateStats(Long id);

    /** 删除知识库（按 id + 租户限定） */
    @Delete("delete from t_knowledge_base where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
