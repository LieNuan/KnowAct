package com.knowact.knowledge.service;

import com.knowact.common.exception.BizException;
import com.knowact.common.util.JsonUtil;
import com.knowact.knowledge.chunk.ChunkStrategy;
import com.knowact.knowledge.chunk.TextChunker;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbChunkMapper;
import com.knowact.knowledge.mapper.KbDocumentMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import com.knowact.knowledge.parser.DocumentParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档入库流水线：解析 → 切片 → 向量化 → 落库
 * 文档状态：PENDING → PARSING → CHUNKING → EMBEDDING → DONE / FAILED
 *
 * 整个流程由 doIngest 一个方法串起来，每一步先把状态写库，方便前端轮询看到进度；
 * 任何一步抛异常都会进入 catch，把文档标记为 FAILED 并记录错误信息。
 */
@Slf4j
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class IngestService {

    private final KbDocumentMapper docMapper;
    private final KnowledgeBaseMapper kbMapper;
    private final KbChunkMapper chunkMapper;
    private final DocumentParser documentParser;
    private final EmbeddingService embeddingService;
    private final SimpleVectorStore vectorStore;

    /**
     * 异步入库：交给名为 ingestExecutor 的线程池执行，调用方立即返回。
     * 注意：@Async 方法必须通过 Spring 代理调用才生效（KnowledgeService 注入后调用，没问题）。
     */
    @Async("ingestExecutor")
    public void ingestAsync(Long docId) {
        doIngest(docId);
    }

    /** 同步入库（演示数据初始化 / QA 文档沉淀使用） */
    public void ingestNow(Long docId) {
        doIngest(docId);
    }

    /**
     * 入库主流程。
     * 注意：这里用 findByIdInternal 查文档和知识库，不带租户条件，
     * 因为入库是后台线程，没有请求上下文（UserContext 里没有租户信息）。
     */
    private void doIngest(Long docId) {
        KbDocument doc = docMapper.findByIdInternal(docId);
        if (doc == null) {
            return;
        }
        KnowledgeBase kb = kbMapper.findByIdInternal(doc.getKbId());
        if (kb == null) {
            docMapper.updateStatus(docId, "FAILED", "知识库不存在");
            return;
        }
        try {
            // 1. 解析：如果文档已经有 content（文本新建或 QA 文档），直接用；否则从文件解析
            docMapper.updateStatus(docId, "PARSING", null);
            String text = doc.getContent();
            if (text == null || text.isBlank()) {
                if (doc.getFilePath() == null || doc.getFilePath().isBlank()) {
                    throw new BizException("文档没有可解析的内容或文件");
                }
                // 按文件类型调用 PDFBox / POI / 文本读取
                text = documentParser.parse(Path.of(doc.getFilePath()), doc.getFileType());
                if (text == null || text.isBlank()) {
                    throw new BizException("未能从文档中解析出有效文本");
                }
                // 规范化换行和空行，并把全文存库（后续重建索引、评测都要用）
                text = TextChunker.normalize(text);
                docMapper.updateContent(docId, text, text.length());
            }

            // 2. 切片：优先用文档上覆盖的策略/参数，没有就用知识库的默认配置
            docMapper.updateStatus(docId, "CHUNKING", null);
            ChunkStrategy strategy = doc.getStrategy() != null && !doc.getStrategy().isBlank()
                    ? ChunkStrategy.from(doc.getStrategy()) : ChunkStrategy.from(kb.getChunkStrategy());
            int size = clampSize(doc.getChunkSize() != null ? doc.getChunkSize() : kb.getChunkSize());
            int overlap = clampOverlap(doc.getChunkOverlap() != null ? doc.getChunkOverlap() : kb.getChunkOverlap(), size);
            List<String> pieces = TextChunker.chunk(text, strategy, size, overlap);
            if (pieces.isEmpty()) {
                throw new BizException("切片结果为空");
            }

            // 3. 校验向量模型并确定维度（实际向量化由 SimpleVectorStore 调用 EmbeddingModel 完成）
            docMapper.updateStatus(docId, "EMBEDDING", null);
            String model = kb.getEmbeddingModel();
            if (!embeddingService.exists(model)) {
                throw new BizException("不支持的 Embedding 模型：" + model);
            }
            int dim = embeddingService.dimension(model);

            // 4. 落库：先清理旧切片及其内存向量（支持重建索引），再组装切片对象
            List<KbChunk> oldChunks = chunkMapper.listByDocId(docId);
            chunkMapper.deleteByDocId(docId);
            vectorStore.delete(oldChunks.stream().map(c -> String.valueOf(c.getId())).toList());
            List<KbChunk> chunks = new ArrayList<>(pieces.size());
            for (int i = 0; i < pieces.size(); i++) {
                String content = pieces.get(i);
                KbChunk chunk = new KbChunk();
                chunk.setKbId(doc.getKbId());
                chunk.setDocId(docId);
                chunk.setTenantId(doc.getTenantId());
                chunk.setChunkIndex(i);
                chunk.setContent(content);
                chunk.setCharCount(content.length());
                chunk.setEmbeddingModel(model);
                chunk.setDim(dim);
                // 元数据同样以 JSON 存，检索结果里可以带出文档名和策略
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("docName", doc.getName());
                meta.put("fileType", doc.getFileType());
                meta.put("strategy", strategy.getCode());
                chunk.setMetadata(JsonUtil.toJson(meta));
                chunks.add(chunk);
            }
            // 每 20 条一批批量插入，减少 SQL 次数
            int batch = 20;
            for (int i = 0; i < chunks.size(); i += batch) {
                chunkMapper.batchInsert(chunks.subList(i, Math.min(chunks.size(), i + batch)));
            }
            // 5. 把切片写入 SimpleVectorStore（内存向量库），由它调用 EmbeddingModel 生成向量
            List<KbChunk> savedChunks = chunkMapper.listByDocId(docId);
            List<Document> vectorDocs = new ArrayList<>(savedChunks.size());
            for (KbChunk c : savedChunks) {
                Map<String, Object> vectorMeta = new LinkedHashMap<>();
                vectorMeta.put("chunkId", c.getId());
                vectorMeta.put("kbId", c.getKbId());
                vectorMeta.put("docId", c.getDocId());
                vectorMeta.put("tenantId", c.getTenantId());
                vectorMeta.put("chunkIndex", c.getChunkIndex());
                vectorMeta.put("docName", doc.getName());
                vectorMeta.put("embeddingModel", model);
                vectorMeta.put("dim", dim);
                vectorDocs.add(Document.builder()
                        .id(String.valueOf(c.getId()))
                        .text(c.getContent())
                        .metadata(vectorMeta)
                        .build());
            }
            vectorStore.add(vectorDocs);
            // 文档标记 DONE，记录切片数，并刷新知识库统计
            docMapper.updateResult(docId, "DONE", null, chunks.size());
            kbMapper.updateStats(kb.getId());
            log.info("文档入库完成 docId={} name={} chunks={} model={} strategy={} size={} overlap={}",
                    docId, doc.getName(), chunks.size(), model, strategy.getCode(), size, overlap);
        } catch (Exception e) {
            // 任何一步失败：记录日志，把文档标记 FAILED 并保存错误信息（截断到 480 字防超长）
            log.error("文档入库失败 docId={} name={}", docId, doc.getName(), e);
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            docMapper.updateStatus(docId, "FAILED", msg.length() > 480 ? msg.substring(0, 480) : msg);
            kbMapper.updateStats(doc.getKbId());
        }
    }

    /** 把分块大小限制在 50 ~ 4000 之间，null 默认 500 */
    public static int clampSize(Integer size) {
        int s = size == null ? 500 : size;
        return Math.max(50, Math.min(4000, s));
    }

    /** 把重叠长度限制在 0 ~ size-1 之间，null 默认 80 */
    public static int clampOverlap(Integer overlap, int size) {
        int o = overlap == null ? 80 : overlap;
        return Math.max(0, Math.min(o, size - 1));
    }
}
