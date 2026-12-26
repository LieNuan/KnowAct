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

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @GetMapping("/bases")
    public Result<List<KnowledgeBase>> listBases() {
        return Result.ok(knowledgeService.listBases());
    }

    @GetMapping("/bases/{id}")
    public Result<KnowledgeBase> getBase(@PathVariable Long id) {
        return Result.ok(knowledgeService.getBase(id));
    }

    @PostMapping("/bases")
    public Result<KnowledgeBase> createBase(@RequestBody KbSaveRequest req) {
        return Result.ok(knowledgeService.createBase(req));
    }

    @PutMapping("/bases/{id}")
    public Result<KnowledgeBase> updateBase(@PathVariable Long id, @RequestBody KbSaveRequest req) {
        return Result.ok(knowledgeService.updateBase(id, req));
    }

    @DeleteMapping("/bases/{id}")
    public Result<Void> deleteBase(@PathVariable Long id) {
        knowledgeService.deleteBase(id);
        return Result.ok();
    }

    @GetMapping("/bases/{kbId}/documents")
    public Result<List<KbDocument>> listDocuments(@PathVariable Long kbId) {
        return Result.ok(knowledgeService.listDocuments(kbId));
    }

    @PostMapping(value = "/bases/{kbId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<KbDocument> uploadDocument(@PathVariable Long kbId, @RequestPart("file") MultipartFile file) {
        return Result.ok(knowledgeService.uploadDocument(kbId, file));
    }

    @PostMapping("/bases/{kbId}/documents/text")
    public Result<KbDocument> createTextDocument(@PathVariable Long kbId, @RequestBody TextDocumentRequest req) {
        return Result.ok(knowledgeService.createTextDocument(kbId, req));
    }

    @DeleteMapping("/documents/{id}")
    public Result<Void> deleteDocument(@PathVariable Long id) {
        knowledgeService.deleteDocument(id);
        return Result.ok();
    }

    @PostMapping("/documents/{id}/reindex")
    public Result<KbDocument> reindex(@PathVariable Long id) {
        return Result.ok(knowledgeService.reindex(id));
    }

    @GetMapping("/documents/{id}/chunks")
    public Result<DocumentChunksVO> chunks(@PathVariable Long id) {
        return Result.ok(knowledgeService.getDocumentChunks(id));
    }

    @PostMapping("/chunk-preview")
    public Result<PreviewResult> preview(@RequestBody ChunkPreviewRequest req) {
        return Result.ok(knowledgeService.preview(req));
    }

    @GetMapping("/embedding-models")
    public Result<List<EmbeddingService.ModelInfo>> embeddingModels() {
        return Result.ok(knowledgeService.embeddingModels());
    }
}
