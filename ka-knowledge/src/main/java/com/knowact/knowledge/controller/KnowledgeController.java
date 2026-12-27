package com.knowact.knowledge.controller;

import com.knowact.common.result.Result;
import com.knowact.knowledge.dto.ChunkPreviewRequest;
import com.knowact.knowledge.dto.DocumentChunksVO;
import com.knowact.knowledge.dto.KbSaveRequest;
import com.knowact.knowledge.dto.PreviewResult;
import com.knowact.knowledge.dto.TextDocumentRequest;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 知识库对外接口（统一前缀 /api/knowledge，经过网关，需要登录）。
 * 分为三块：知识库 CRUD、文档管理与切片预览、可用的 Embedding 模型列表。
 * 所有操作都按 UserContext.tenantId() 做租户隔离。
 */
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入 KnowledgeService
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    /** 查询当前租户的知识库列表（按 id 倒序） */
    @GetMapping("/bases")
    public Result<List<KnowledgeBase>> listBases() {
        return Result.ok(knowledgeService.listBases());
    }

    /** 查询单个知识库详情；不存在或不属于当前租户返回 404 */
    @GetMapping("/bases/{id}")
    public Result<KnowledgeBase> getBase(@PathVariable Long id) {
        return Result.ok(knowledgeService.getBase(id));
    }

    /**
     * 新建知识库
     * 请求体：{"name":"名称","description":"描述","embeddingModel":"text-embedding-v3",
     *          "chunkStrategy":"recursive","chunkSize":500,"chunkOverlap":80}
     * 只有 name 必填，其余有默认值。
     */
    @PostMapping("/bases")
    public Result<KnowledgeBase> createBase(@RequestBody KbSaveRequest req) {
        return Result.ok(knowledgeService.createBase(req));
    }

    /** 更新知识库（为空的字段保留原值） */
    @PutMapping("/bases/{id}")
    public Result<KnowledgeBase> updateBase(@PathVariable Long id, @RequestBody KbSaveRequest req) {
        return Result.ok(knowledgeService.updateBase(id, req));
    }

    /** 删除知识库（级联删除该库下全部文档与切片） */
    @DeleteMapping("/bases/{id}")
    public Result<Void> deleteBase(@PathVariable Long id) {
        knowledgeService.deleteBase(id);
        return Result.ok();
    }

    /** 查询某个知识库下的文档列表（不返回 content 全文，减小响应体积） */
    @GetMapping("/bases/{kbId}/documents")
    public Result<List<KbDocument>> listDocuments(@PathVariable Long kbId) {
        return Result.ok(knowledgeService.listDocuments(kbId));
    }

    /**
     * 上传文件入库（multipart/form-data，字段名 file，支持 pdf / docx / md / txt，最大 30MB）
     * 只负责保存文件并插入一条 PENDING 状态的文档记录，真正的解析切片在后台线程异步执行。
     */
    @PostMapping(value = "/bases/{kbId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<KbDocument> uploadDocument(@PathVariable Long kbId, @RequestPart("file") MultipartFile file) {
        return Result.ok(knowledgeService.uploadDocument(kbId, file));
    }

    /**
     * 直接粘贴文本新建文档（不用上传文件）
     * 请求体：{"name":"补充说明.md","content":"...","strategy":"recursive","chunkSize":500,"chunkOverlap":80}
     * 后三个可选，用于覆盖知识库默认切片参数。
     */
    @PostMapping("/bases/{kbId}/documents/text")
    public Result<KbDocument> createTextDocument(@PathVariable Long kbId, @RequestBody TextDocumentRequest req) {
        return Result.ok(knowledgeService.createTextDocument(kbId, req));
    }

    /** 删除文档（同时删除它的全部切片，并刷新知识库统计数） */
    @DeleteMapping("/documents/{id}")
    public Result<Void> deleteDocument(@PathVariable Long id) {
        knowledgeService.deleteDocument(id);
        return Result.ok();
    }

    /** 重建文档索引：把状态重置为 PENDING 后重新走一遍解析→切片→向量化（处理中的文档不允许） */
    @PostMapping("/documents/{id}/reindex")
    public Result<KbDocument> reindex(@PathVariable Long id) {
        return Result.ok(knowledgeService.reindex(id));
    }

    /** 查询某篇文档已入库的切片列表（不返回向量数组，仅用于前端展示） */
    @GetMapping("/documents/{id}/chunks")
    public Result<DocumentChunksVO> chunks(@PathVariable Long id) {
        return Result.ok(knowledgeService.getDocumentChunks(id));
    }

    /**
     * 切片预览：用指定策略/大小/重叠对文本或文档全文模拟切片，只返回预览结果，不影响已入库切片。
     * 请求体：{"docId":5,"strategy":"sentence","chunkSize":200,"chunkOverlap":20}（text 与 docId 二选一）
     */
    @PostMapping("/chunk-preview")
    public Result<PreviewResult> preview(@RequestBody ChunkPreviewRequest req) {
        return Result.ok(knowledgeService.preview(req));
    }

    /** 查询可用的 Embedding 模型（阿里云百炼 text-embedding-v3，未配置 API Key 时返回空列表） */
    @GetMapping("/embedding-models")
    public Result<List<EmbeddingService.ModelInfo>> embeddingModels() {
        return Result.ok(knowledgeService.embeddingModels());
    }
}
