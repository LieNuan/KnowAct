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
import org.springframework.ai.vectorstore.SimpleVectorStore;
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

/**
 * 知识库业务类：知识库 CRUD、文档上传/新建/删除/重建索引、切片预览、QA 文档沉淀。
 * 真正的解析、切片、向量化在 IngestService 里异步完成，这里只负责创建记录并触发入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class KnowledgeService {

    /** 允许上传的文件扩展名 -> 归一化后的 fileType（markdown 统一当 md 处理） */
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
    private final SimpleVectorStore vectorStore;

    /** 上传文件保存目录，来自 application.yml 的 knowact.upload-dir */
    @Value("${knowact.upload-dir:./data/uploads}")
    private String uploadDir;

    // ---------------- 知识库 ----------------

    /** 查询当前租户的知识库列表 */
    public List<KnowledgeBase> listBases() {
        return kbMapper.listByTenant(UserContext.tenantId());
    }

    /** 查询单个知识库，不存在抛 404（带租户隔离） */
    public KnowledgeBase getBase(Long id) {
        KnowledgeBase kb = kbMapper.findById(id, UserContext.tenantId());
        if (kb == null) {
            throw new BizException(404, "知识库不存在");
        }
        return kb;
    }

    /**
     * 新建知识库：校验名称、Embedding 模型是否存在，切片参数做范围钳制后入库。
     * 默认值：模型取当前默认向量模型（阿里云百炼 text-embedding-v3）、
     * 策略 recursive、大小 500、重叠 80。
     */
    public KnowledgeBase createBase(KbSaveRequest req) {
        if (!StringUtils.hasText(req.getName())) {
            throw new BizException("知识库名称不能为空");
        }
        KnowledgeBase kb = new KnowledgeBase();
        kb.setTenantId(UserContext.tenantId());
        kb.setName(req.getName().trim());
        kb.setDescription(req.getDescription());
        String model = StringUtils.hasText(req.getEmbeddingModel()) ? req.getEmbeddingModel().trim() : embeddingService.defaultModel();
        if (!embeddingService.exists(model)) {
            throw new BizException("不支持的 Embedding 模型：" + model);
        }
        kb.setEmbeddingModel(model);
        // ChunkStrategy.from 把字符串转成枚举，非法值抛业务异常；getCode 取回小写 code 存库
        kb.setChunkStrategy(ChunkStrategy.from(req.getChunkStrategy()).getCode());
        // clampSize / clampOverlap 把参数限制在合法范围内（50~4000，overlap < size）
        int size = IngestService.clampSize(req.getChunkSize());
        kb.setChunkSize(size);
        kb.setChunkOverlap(IngestService.clampOverlap(req.getChunkOverlap(), size));
        kb.setCreatedBy(UserContext.userId());
        kbMapper.insert(kb);
        return kbMapper.findById(kb.getId(), kb.getTenantId());
    }

    /**
     * 更新知识库：请求里为空的字段保留原值；
     * 注意 chunkSize 变了以后，chunkOverlap 会按新的 size 重新钳制。
     */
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

    /** 删除知识库：先删内存向量、再删切片、文档、知识库本身 */
    public void deleteBase(Long id) {
        KnowledgeBase kb = getBase(id);
        vectorStore.delete(chunkMapper.listIdsByKbId(kb.getId()).stream().map(String::valueOf).toList());
        chunkMapper.deleteByKbId(kb.getId());
        docMapper.deleteByKbId(kb.getId());
        kbMapper.delete(kb.getId(), kb.getTenantId());
    }

    // ---------------- 文档 ----------------

    /** 查询某个知识库下的文档列表（先校验知识库归属当前租户） */
    public List<KbDocument> listDocuments(Long kbId) {
        getBase(kbId);
        return docMapper.listByKb(kbId, UserContext.tenantId());
    }

    /**
     * 上传文件并触发异步入库：
     * 1. 校验文件非空、扩展名在白名单内；
     * 2. 保存到 uploadDir/{tenantId}/{kbId}/{随机UUID}.{ext}，避免重名覆盖；
     * 3. 插入 PENDING 状态的文档记录；
     * 4. 调用 ingestAsync 在后台线程执行解析→切片→向量化，接口立刻返回。
     */
    public KbDocument uploadDocument(Long kbId, MultipartFile file) {
        KnowledgeBase kb = getBase(kbId);
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }
        // 清理文件名：去掉路径部分（防止 ../ 目录穿越），只保留纯文件名
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename());
        original = original.replace("\\", "/");
        if (original.contains("/")) {
            original = original.substring(original.lastIndexOf('/') + 1);
        }
        // 取扩展名并转小写，查白名单得到归一化 fileType
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        String fileType = ALLOWED_TYPES.get(ext);
        if (fileType == null) {
            throw new BizException("仅支持 pdf、docx、md、txt 文件");
        }
        try {
            // 按租户 / 知识库分目录存放
            Path dir = Path.of(uploadDir).toAbsolutePath().normalize().resolve(String.valueOf(kb.getTenantId())).resolve(String.valueOf(kbId));
            Files.createDirectories(dir);
            // 磁盘文件名用 UUID，原始文件名只存数据库用于展示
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
            // 异步入库：方法立即返回，后台线程池负责解析/切片/向量化
            ingestService.ingestAsync(doc.getId());
            return docMapper.findById(doc.getId(), kb.getTenantId());
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }
    }

    /**
     * 直接粘贴文本新建文档：不走文件解析，content 直接存库，然后异步切片和向量化。
     * strategy / chunkSize / chunkOverlap 可选，不传就沿用知识库默认配置。
     */
    public KbDocument createTextDocument(Long kbId, TextDocumentRequest req) {
        KnowledgeBase kb = getBase(kbId);
        if (!StringUtils.hasText(req.getContent())) {
            throw new BizException("文档内容不能为空");
        }
        // 没起名字就用“文本_时间戳.md”
        String name = StringUtils.hasText(req.getName()) ? req.getName().trim() : "文本_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".md";
        String strategy = null;
        if (StringUtils.hasText(req.getStrategy())) {
            strategy = ChunkStrategy.from(req.getStrategy()).getCode();
        }
        Integer size = req.getChunkSize();
        if (size != null) {
            size = IngestService.clampSize(size);
        }
        // 只传了 overlap 没传 size 时，按默认 500 来钳制
        Integer overlap = req.getChunkOverlap() != null ? IngestService.clampOverlap(req.getChunkOverlap(), size == null ? 500 : size) : null;

        KbDocument doc = new KbDocument();
        doc.setKbId(kbId);
        doc.setTenantId(kb.getTenantId());
        doc.setName(name);
        doc.setFileType("md");
        // 字节数按 UTF-8 计算，和上传文件时的 fileSize 含义保持一致
        doc.setFileSize((long) req.getContent().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        // 先做文本规范化（换行统一、压缩空行），存库供后续重切片和评测使用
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

    /** 删除文档：删内存向量、切片、文档，刷新知识库的文档数/切片数统计 */
    public void deleteDocument(Long id) {
        KbDocument doc = requireDocument(id);
        vectorStore.delete(chunkMapper.listByDocId(id).stream().map(c -> String.valueOf(c.getId())).toList());
        chunkMapper.deleteByDocId(id);
        docMapper.delete(id, doc.getTenantId());
        kbMapper.updateStats(doc.getKbId());
    }

    /**
     * 重建索引：把文档状态重置为 PENDING 后重新异步入库。
     * 如果文档正在处理中（PENDING/PARSING/CHUNKING/EMBEDDING）则拒绝，避免重复处理。
     */
    public KbDocument reindex(Long id) {
        KbDocument doc = requireDocument(id);
        if (List.of("PENDING", "PARSING", "CHUNKING", "EMBEDDING").contains(doc.getStatus())) {
            throw new BizException("文档正在处理中，请稍后再试");
        }
        docMapper.updateStatus(id, "PENDING", null);
        ingestService.ingestAsync(id);
        return docMapper.findById(id, doc.getTenantId());
    }

    /** 查询文档已入库的切片（不返回向量），用于前端切片预览 */
    public DocumentChunksVO getDocumentChunks(Long id) {
        KbDocument doc = requireDocument(id);
        List<KbChunk> chunks = chunkMapper.listByDocId(id);
        return new DocumentChunksVO(doc, chunks);
    }

    /**
     * 切片预览：只调用 TextChunker 模拟切片并统计（块数、平均/最大/最小长度），不写库。
     * 输入可以是直接传的 text，也可以是知识库里某篇文档的全文（docId）。
     */
    public PreviewResult preview(ChunkPreviewRequest req) {
        UserContext.require(); // 仅校验已登录
        String text;
        if (req.getDocId() != null) {
            KbDocument doc = requireDocument(req.getDocId());
            // 列表查询不返回 content，这里按 id 单独取全文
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
        // 核心：调用切片器得到片段列表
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

    /**
     * 把一条待补充问答变成知识库里的 QA 文档（ka-eval 审核通过后调用）。
     * 内容格式固定为「问题：...\n答案：...」，fileType=qa、strategy=qa，
     * 用 ingestNow 同步入库，保证返回时状态已经是 DONE。
     */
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
        // 文档名默认取问题前 24 个字，超长加省略号，统一 .md 后缀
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
        // 同步入库：等切片和向量化都完成再返回
        ingestService.ingestNow(doc.getId());
        KbDocument done = docMapper.findByIdInternal(doc.getId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("docId", doc.getId());
        result.put("docName", doc.getName());
        result.put("status", done.getStatus());
        result.put("chunkCount", done.getChunkCount());
        return result;
    }

    /** 查询可用的 Embedding 模型列表 */
    public List<EmbeddingService.ModelInfo> embeddingModels() {
        return embeddingService.listModels();
    }

    /** 按 id + 租户查文档，不存在抛 404 */
    private KbDocument requireDocument(Long id) {
        KbDocument doc = docMapper.findById(id, UserContext.tenantId());
        if (doc == null) {
            throw new BizException(404, "文档不存在");
        }
        return doc;
    }
}
