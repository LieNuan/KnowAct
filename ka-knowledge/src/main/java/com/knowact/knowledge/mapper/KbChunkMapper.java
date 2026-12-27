package com.knowact.knowledge.mapper;

import com.knowact.knowledge.entity.KbChunk;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * t_kb_chunk 表（知识切片）的数据访问接口。
 * 切片是检索的最小单位，存原文 + 向量 JSON + 模型信息 + 元数据。
 */
@Mapper
public interface KbChunkMapper {

    /**
     * 查询某篇文档的切片列表（不查 embedding 向量列，减小响应体积，给前端切片预览用）
     */
    @Select("select id, kb_id, doc_id, tenant_id, chunk_index, content, char_count, embedding_model, dim, metadata, created_at " +
            "from t_kb_chunk where doc_id = #{docId} order by chunk_index")
    List<KbChunk> listByDocId(Long docId);

    /** 查询某篇文档的切片，包含 embedding 向量（内部用） */
    @Select("select * from t_kb_chunk where doc_id = #{docId} order by chunk_index")
    List<KbChunk> listWithEmbeddingByDocId(Long docId);

    /** 查询某租户全部切片，并 left join 文档表带出 doc_name */
    @Select("select c.*, d.name as doc_name from t_kb_chunk c left join t_kb_document d on c.doc_id = d.id " +
            "where c.tenant_id = #{tenantId} order by c.id")
    List<KbChunk> listAllForTenant(Long tenantId);

    /**
     * 按多个知识库 ID 查询切片（运行时检索的核心查询）。
     * <foreach> 把 kbIds 列表拼成 in (1,2,3) 的 SQL；同时 left join 文档表带出文档名。
     */
    @Select("<script>" +
            "select c.*, d.name as doc_name from t_kb_chunk c left join t_kb_document d on c.doc_id = d.id " +
            "where c.tenant_id = #{tenantId} and c.kb_id in " +
            "<foreach collection='kbIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "order by c.id" +
            "</script>")
    List<KbChunk> listByKbIds(@Param("tenantId") Long tenantId, @Param("kbIds") List<Long> kbIds);

    /**
     * 批量插入切片：一条 insert 语句插入多个 values，减少数据库往返次数。
     * <foreach> 遍历 chunks 列表，每项生成一行 (值1, 值2, ...)，行之间用逗号分隔。
     */
    @Insert("<script>" +
            "insert into t_kb_chunk(kb_id, doc_id, tenant_id, chunk_index, content, char_count, embedding, embedding_model, dim, metadata) values " +
            "<foreach collection='chunks' item='c' separator=','>" +
            "(#{c.kbId}, #{c.docId}, #{c.tenantId}, #{c.chunkIndex}, #{c.content}, #{c.charCount}, #{c.embedding}, #{c.embeddingModel}, #{c.dim}, #{c.metadata})" +
            "</foreach>" +
            "</script>")
    int batchInsert(@Param("chunks") List<KbChunk> chunks);

    /** 删除某篇文档的全部切片（删除文档、重建索引前调用） */
    @Delete("delete from t_kb_chunk where doc_id = #{docId}")
    int deleteByDocId(Long docId);

    /** 删除某个知识库的全部切片（删除知识库时调用） */
    @Delete("delete from t_kb_chunk where kb_id = #{kbId}")
    int deleteByKbId(Long kbId);
}
