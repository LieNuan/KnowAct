package com.knowact.knowledge.mapper;

import com.knowact.knowledge.entity.KbChunk;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KbChunkMapper {

    @Select("select id, kb_id, doc_id, tenant_id, chunk_index, content, char_count, embedding_model, dim, metadata, created_at " +
            "from t_kb_chunk where doc_id = #{docId} order by chunk_index")
    List<KbChunk> listByDocId(Long docId);

    @Select("select * from t_kb_chunk where doc_id = #{docId} order by chunk_index")
    List<KbChunk> listWithEmbeddingByDocId(Long docId);

    @Select("select c.*, d.name as doc_name from t_kb_chunk c left join t_kb_document d on c.doc_id = d.id " +
            "where c.tenant_id = #{tenantId} order by c.id")
    List<KbChunk> listAllForTenant(Long tenantId);

    @Select("<script>" +
            "select c.*, d.name as doc_name from t_kb_chunk c left join t_kb_document d on c.doc_id = d.id " +
            "where c.tenant_id = #{tenantId} and c.kb_id in " +
            "<foreach collection='kbIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "order by c.id" +
            "</script>")
    List<KbChunk> listByKbIds(@Param("tenantId") Long tenantId, @Param("kbIds") List<Long> kbIds);

    @Insert("<script>" +
            "insert into t_kb_chunk(kb_id, doc_id, tenant_id, chunk_index, content, char_count, embedding, embedding_model, dim, metadata) values " +
            "<foreach collection='chunks' item='c' separator=','>" +
            "(#{c.kbId}, #{c.docId}, #{c.tenantId}, #{c.chunkIndex}, #{c.content}, #{c.charCount}, #{c.embedding}, #{c.embeddingModel}, #{c.dim}, #{c.metadata})" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("chunks") List<KbChunk> chunks);

    @Delete("delete from t_kb_chunk where doc_id = #{docId}")
    int deleteByDocId(Long docId);

    @Delete("delete from t_kb_chunk where kb_id = #{kbId}")
    int deleteByKbId(Long kbId);
}
