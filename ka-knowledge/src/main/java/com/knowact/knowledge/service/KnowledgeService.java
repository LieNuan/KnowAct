package com.knowact.knowledge.service;

import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.knowledge.chunk.ChunkStrategy;
import com.knowact.knowledge.chunk.TextChunker;
import com.knowact.knowledge.dto.ChunkPreviewItem;
import com.knowact.knowledge.dto.ChunkPreviewRequest;
import com.knowact.knowledge.dto.DocumentChunksVO;
import com.knowact.knowledge.dto.KbSaveRequest;
import com.knowact.knowledge.dto.PreviewResult;
import com.knowact.knowledge.dto.QaDocRequest;
import com.knowact.knowledge.dto.TextDocumentRequest;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbChunkMapper;
import com.knowact.knowledge.mapper.KbDocumentMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "pdf", "pdf",
            "docx", "docx",
            "md", "md",
            "markdown", "md",
            "txt", "txt"
    );

    private final KnowledgeBaseMapper kbMapper;
    private final KbDocumentMapper docMapper;
    private final KbChunkMapper chunkMapper;
    private final IngestService ingestService;
    private final EmbeddingService embeddingService;

    @Value("${knowact.upload-dir:./data/uploads}")
    private String uploadDir;

    // ---------------- 知识库 ----------------

    public List<KnowledgeBase> listBases() {
        return kbMapper.listByTenant(UserContext.tenantId());
    }

    public KnowledgeBase getBase(Long id) {
        KnowledgeBase kb = kbMapper.findById(id, UserContext.tenantId());
        if (kb == null) {
            throw new BizException(404, "知识库不存在");
        }
        return kb;
    }

    public KnowledgeBase createBase(KbSaveRequest req) {
        if (!StringUtils.hasText(req.getName())) {
            throw new BizException("知识库名称不能为空");
        }
        KnowledgeBase kb = new KnowledgeBase();
        kb.setTenantId(UserContext.tenantId());
        kb.setName(req.getName().trim());
        kb.setDescription(req.getDescription());
        String model = StringUtils.hasText(req.getEmbeddingModel()) ? req.getEmbeddingModel().trim() : "local-hash-512";
        if (!embeddingService.exists(model)) {
            throw new BizException("不支持的 Embedding 模型：" + model);
        }
        kb.setEmbeddingModel(model);
        kb.setChunkStrategy(ChunkStrategy.from(req.getChunkStrategy()).getCode());
        int size = IngestService.clampSize(req.getChunkSize());
        kb.setChunkSize(size);
        kb.setChunkOverlap(IngestService.clampOverlap(req.getChunkOverlap(), size));
        kb.setCreatedBy(UserContext.userId());
        kbMapper.insert(kb);
        return kbMapper.findById(kb.getId(), kb.getTenantId());
    }

    public KnowledgeBase updateBase(Long id, KbSaveRequest req) {
        KnowledgeBase kb = getBase(id);
        if (StringUtils.hasText(req.getName())) {
            kb.setName(req.getName().trim());
        }
        if (req.getDescription() != null) {
            kb.setDescription(req.getDescription());
        }
        if (StringUtils.hasText(req.getEmbeddingModel())) {
            if (!embeddingService.exists(req.getEmbeddingModel())) {
                throw new BizException("不支持的 Embedding 模型：" + req.getEmbeddingModel());
            }
            kb.setEmbeddingModel(req.getEmbeddingModel());
        }
        if (StringUtils.hasText(req.getChunkStrategy())) {
            kb.setChunkStrategy(ChunkStrategy.from(req.getChunkStrategy()).getCode());
        }
        int size = IngestService.clampSize(req.getChunkSize() != null ? req.getChunkSize() : kb.getChunkSize());
        kb.setChunkSize(size);
        kb.setChunkOverlap(IngestService.clampOverlap(
                req.getChunkOverlap() != null ? req.getChunkOverlap() : kb.getChunkOverlap(), size));
        kbMapper.update(kb);
        return kbMapper.findById(id, kb.getTenantId());
    }

    public void deleteBase(Long id) {
        KnowledgeBase kb = getBase(id);
        chunkMapper.deleteByKbId(kb.getId());
        docMapper.deleteByKbId(kb.getId());
        kbMapper.delete(kb.getId(), kb.getTenantId());
    }

    // ---------------- 文档 ----------------

    public List<KbDocument> listDocuments(Long kbId) {
        getBase(kbId);
        return docMapper.listByKb(kbId, UserContext.tenantId());
    }

    public KbDocument uploadDocument(Long kbId, MultipartFile file) {
        KnowledgeBase kb = getBase(kbId);
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename());
        original = original.replace("\\", "/");
        if (original.contains("/")) {
            original = original.substring(original.lastIndexOf('/') + 1);
        }
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        String fileType = ALLOWED_TYPES.get(ext);
        if (fileType == null) {
            throw new BizException("仅支持 pdf、docx、md、txt 文件");
        }
        try {
            Path dir = Path.of(uploadDir).toAbsolutePath().normalize().resolve(String.valueOf(kb.getTenantId())).resolve(String.valueOf(kbId));
            Files.createDirectories(dir);
            Path target = dir.resolve(UUID.randomUUID().toString().replace("-", "") + "." + fileType);
            file.transferTo(target.toFile());

            KbDocument doc = new KbDocument();
            doc.setKbId(kbId);
            doc.setTenantId(kb.getTenantId());
            doc.setName(original);
            doc.setFileType(fileType);
            doc.setFilePath(target.toString());
            doc.setFileSize(file.getSize());
            doc.setStatus("PENDING");
            doc.setCreatedBy(UserContext.userId());
            docMapper.insert(doc);
            ingestService.ingestAsync(doc.getId());
            return docMapper.findById(doc.getId(), kb.getTenantId());
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }
    }

    public KbDocument createTextDocument(Long kbId, TextDocumentRequest req) {
        KnowledgeBase kb = getBase(kbId);
        if (!StringUtils.hasText(req.getContent())) {
            throw new BizException("文档内容不能为空");
        }
        String name = StringUtils.hasText(req.getName()) ? req.getName().trim() : "文本_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".md";
        String strategy = null;
        if (StringUtils.hasText(req.getStrategy())) {
            strategy = ChunkStrategy.from(req.getStrategy()).getCode();
        }
        Integer size = req.getChunkSize();
        if (size != null) {
            size = IngestService.clampSize(size);
        }
        Integer overlap = req.getChunkOverlap() != null ? IngestService.clampOverlap(req.getChunkOverlap(), size == null ? 500 : size) : null;

        KbDocument doc = new KbDocument();
        doc.setKbId(kbId);
        doc.setTenantId(kb.getTenantId());
        doc.setName(name);
        doc.setFileType("md");
        doc.setFileSize((long) req.getContent().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        doc.setContent(TextChunker.normalize(req.getContent()));
        doc.setCharCount(doc.getContent().length());
        doc.setStrategy(strategy);
        doc.setChunkSize(size);
        doc.setChunkOverlap(overlap);
        doc.setStatus("PENDING");
        doc.setCreatedBy(UserContext.userId());
        docMapper.insert(doc);
        ingestService.ingestAsync(doc.getId());
        return docMapper.findById(doc.getId(), kb.getTenantId());
    }

    public void deleteDocument(Long id) {
        KbDocument doc = requireDocument(id);
        chunkMapper.deleteByDocId(id);
        docMapper.delete(id, doc.getTenantId());
        kbMapper.updateStats(doc.getKbId());
    }

    public KbDocument reindex(Long id) {
        KbDocument doc = requireDocument(id);
        if (List.of("PENDING", "PARSING", "CHUNKING", "EMBEDDING").contains(doc.getStatus())) {
            throw new BizException("文档正在处理中，请稍后再试");
        }
        docMapper.updateStatus(id, "PENDING", null);
        ingestService.ingestAsync(id);
        return docMapper.findById(id, doc.getTenantId());
    }

    public DocumentChunksVO getDocumentChunks(Long id) {
        KbDocument doc = requireDocument(id);
        List<KbChunk> chunks = chunkMapper.listByDocId(id);
        return new DocumentChunksVO(doc, chunks);
    }

    public PreviewResult preview(ChunkPreviewRequest req) {
        UserContext.require();
        String text;
        if (req.getDocId() != null) {
            KbDocument doc = requireDocument(req.getDocId());
            KbDocument full = docMapper.findByIdInternal(doc.getId());
            text = full.getContent();
            if (!StringUtils.hasText(text)) {
                throw new BizException("文档尚未解析出文本内容，请等待解析完成或重新索引");
            }
        } else {
            text = req.getText();
        }
        if (!StringUtils.hasText(text)) {
            throw new BizException("请提供预览文本或选择知识库文档");
        }
        ChunkStrategy strategy = ChunkStrategy.from(req.getStrategy());
        int size = IngestService.clampSize(req.getChunkSize());
        int overlap = IngestService.clampOverlap(req.getChunkOverlap(), size);
        List<String> pieces = TextChunker.chunk(text, strategy, size, overlap);

        List<ChunkPreviewItem> items = new ArrayList<>();
        int total = 0;
        int max = 0;
        int min = Integer.MAX_VALUE;
        for (int i = 0; i < pieces.size(); i++) {
            int len = pieces.get(i).length();
            items.add(new ChunkPreviewItem(i, pieces.get(i), len));
            total += len;
            max = Math.max(max, len);
            min = Math.min(min, len);
        }
        PreviewResult result = new PreviewResult();
        result.setStrategy(strategy.getCode());
        result.setChunkSize(size);
        result.setChunkOverlap(overlap);
        result.setChunkCount(items.size());
        result.setTotalChars(total);
        result.setAvgChars(items.isEmpty() ? 0 : total / items.size());
        result.setMaxChars(max);
        result.setMinChars(items.isEmpty() ? 0 : min);
        result.setChunks(items);
        return result;
    }

    // ---------------- 反馈沉淀：QA 文档入知识库 ----------------

    public Map<String, Object> createQaDoc(QaDocRequest req) {
        if (req.getTenantId() == null || req.getKbId() == null) {
            throw new BizException("tenantId 与 kbId 不能为空");
        }
        if (!StringUtils.hasText(req.getQuestion()) || !StringUtils.hasText(req.getAnswer())) {
            throw new BizException("问题与答案不能为空");
        }
        KnowledgeBase kb = kbMapper.findById(req.getKbId(), req.getTenantId());
        if (kb == null) {
            throw new BizException("目标知识库不存在");
        }
        String question = req.getQuestion().trim();
        String content = "问题：" + question + "\n答案：" + req.getAnswer().trim();
        String title = req.getTitle();
        if (!StringUtils.hasText(title)) {
            title = question.length() > 24 ? question.substring(0, 24) + "…" : question;
        }
        if (!title.toLowerCase().endsWith(".md")) {
            title = title + ".md";
        }
        KbDocument doc = new KbDocument();
        doc.setKbId(kb.getId());
        doc.setTenantId(kb.getTenantId());
        doc.setName(title);
        doc.setFileType("qa");
        doc.setFileSize((long) content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        doc.setContent(content);
        doc.setCharCount(content.length());
        doc.setStrategy("qa");
        doc.setStatus("PENDING");
        doc.setCreatedBy(0L);
        docMapper.insert(doc);
        ingestService.ingestNow(doc.getId());
        KbDocument done = docMapper.findByIdInternal(doc.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("docId", doc.getId());
        result.put("docName", doc.getName());
        result.put("status", done.getStatus());
        result.put("chunkCount", done.getChunkCount());
        return result;
    }

    public List<EmbeddingService.ModelInfo> embeddingModels() {
        return embeddingService.listModels();
    }

    private KbDocument requireDocument(Long id) {
        KbDocument doc = docMapper.findById(id, UserContext.tenantId());
        if (doc == null) {
            throw new BizException(404, "文档不存在");
        }
        return doc;
    }
}
