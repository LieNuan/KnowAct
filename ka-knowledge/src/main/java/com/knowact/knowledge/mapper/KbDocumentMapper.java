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

/**
 * t_kb_document 表（知识库文档）的数据访问接口。
 * 注意：列表/详情查询特意不查 content 全文列（用 COLUMNS 常量列字段），
 * 避免把大字段带出来拖慢接口；需要全文时再按 id 单独查。
 */
@Mapper
public interface KbDocumentMapper {

    /** 列表/详情查询的字段清单：不含 content 大字段 */
    String COLUMNS = "id, kb_id, tenant_id, name, file_type, file_path, file_size, strategy, chunk_size, chunk_overlap, " +
            "status, error_msg, char_count, chunk_count, created_by, created_at, updated_at";

    /** 查询某知识库下的文档列表（不含 content 全文） */
    @Select("select " + COLUMNS + " from t_kb_document where kb_id = #{kbId} and tenant_id = #{tenantId} order by id desc")
    List<KbDocument> listByKb(@Param("kbId") Long kbId, @Param("tenantId") Long tenantId);

    /** 按 id + 租户查文档（不含 content 全文） */
    @Select("select " + COLUMNS + " from t_kb_document where id = #{id} and tenant_id = #{tenantId}")
    KbDocument findById(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 按 id 查文档，包含 content 全文（内部/异步线程用） */
    @Select("select * from t_kb_document where id = #{id}")
    KbDocument findByIdInternal(Long id);

    /** 评测重建索引时读取知识库全部文档（含全文） */
    @Select("select * from t_kb_document where kb_id = #{kbId} and tenant_id = #{tenantId} order by id")
    List<KbDocument> listForIndex(@Param("kbId") Long kbId, @Param("tenantId") Long tenantId);

    /** 新增文档；char_count 用 ifnull 兜底为 0，插入后自增主键回填到 doc.id */
    @Insert("insert into t_kb_document(kb_id, tenant_id, name, file_type, file_path, file_size, content, char_count, strategy, chunk_size, chunk_overlap, status, created_by) " +
            "values(#{kbId}, #{tenantId}, #{name}, #{fileType}, #{filePath}, #{fileSize}, #{content}, ifnull(#{charCount}, 0), #{strategy}, #{chunkSize}, #{chunkOverlap}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KbDocument doc);

    /** 更新文档状态和错误信息（入库流水线每推进一步就调用一次） */
    @Update("update t_kb_document set status = #{status}, error_msg = #{errorMsg}, updated_at = now() where id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("errorMsg") String errorMsg);

    /** 解析出全文后保存 content 和字符数，同时状态置为 PARSING */
    @Update("update t_kb_document set content = #{content}, char_count = #{charCount}, status = 'PARSING', updated_at = now() where id = #{id}")
    int updateContent(@Param("id") Long id, @Param("content") String content, @Param("charCount") Integer charCount);

    /** 入库结束：写入最终状态（DONE/FAILED）、错误信息、切片数量 */
    @Update("update t_kb_document set status = #{status}, error_msg = #{errorMsg}, chunk_count = #{chunkCount}, updated_at = now() where id = #{id}")
    int updateResult(@Param("id") Long id, @Param("status") String status, @Param("errorMsg") String errorMsg, @Param("chunkCount") Integer chunkCount);

    /** 删除单篇文档（按 id + 租户限定） */
    @Delete("delete from t_kb_document where id = #{id} and tenant_id = #{tenantId}")
    int delete(@Param("id") Long id, @Param("tenantId") Long tenantId);

    /** 删除知识库下的全部文档（删知识库时级联用） */
    @Delete("delete from t_kb_document where kb_id = #{kbId}")
    int deleteByKbId(Long kbId);

    /** 统计知识库下文档数量 */
    @Select("select count(*) from t_kb_document where kb_id = #{kbId}")
    int countByKbId(Long kbId);

    /** 统计知识库里是否已有同名文档（示例数据初始化时用来去重） */
    @Select("select count(*) from t_kb_document where kb_id = #{kbId} and name = #{name}")
    int countByKbAndName(@Param("kbId") Long kbId, @Param("name") String name);
}
