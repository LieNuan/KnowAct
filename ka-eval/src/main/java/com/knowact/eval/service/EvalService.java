package com.knowact.eval.service;

import com.knowact.common.context.AuthUser;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.util.JsonUtil;
import com.knowact.eval.dto.DatasetRequest;
import com.knowact.eval.dto.EvalQaRequest;
import com.knowact.eval.dto.RunRequest;
import com.knowact.eval.entity.EvalDataset;
import com.knowact.eval.entity.EvalQa;
import com.knowact.eval.entity.EvalRun;
import com.knowact.eval.feign.KnowledgeClient;
import com.knowact.eval.feign.dto.BuildIndexReq;
import com.knowact.eval.feign.dto.EvalSearchReq;
import com.knowact.eval.feign.dto.ModelInfoDTO;
import com.knowact.eval.feign.dto.RetrievedChunk;
import com.knowact.eval.mapper.EvalDatasetMapper;
import com.knowact.eval.mapper.EvalQaMapper;
import com.knowact.eval.mapper.EvalRunMapper;
import com.knowact.eval.mapper.FeedbackMapper;
import com.knowact.eval.mapper.PendingQaMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 评测核心业务：评测集 / QA 题目管理、评测选项、评测运行、评测看板。
 * 评测运行会通过 Feign 调 ka-knowledge 的内部接口：
 * 先用指定分块策略/模型在内存中重建一份临时索引，再逐题检索，
 * 按题目配置的期望文档名/关键词判断是否命中，最后汇总 Recall@K、Hit@1、MRR 等指标。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvalService {

    /** 评测集 Mapper */
    private final EvalDatasetMapper datasetMapper;
    /** QA 题目 Mapper */
    private final EvalQaMapper qaMapper;
    /** 评测运行记录 Mapper */
    private final EvalRunMapper runMapper;
    /** 反馈 Mapper（看板里统计赞/踩数量与趋势用） */
    private final FeedbackMapper feedbackMapper;
    /** 待补充问答 Mapper（看板里统计各状态数量用） */
    private final PendingQaMapper pendingQaMapper;
    /** 调用 ka-knowledge：构建评测索引、评测检索、查 Embedding 模型列表 */
    private final KnowledgeClient knowledgeClient;

    // ---------------- 数据集 ----------------

    /** 查询当前租户的评测集列表，kbId 不为空时只查该知识库下的 */
    public List<EvalDataset> listDatasets(Long kbId) {
        return datasetMapper.list(UserContext.tenantId(), kbId);
    }

    /** 新建评测集：名称必填，且必须绑定一个知识库 */
    public EvalDataset createDataset(DatasetRequest req) {
        if (!StringUtils.hasText(req.getName())) {
            throw new BizException("数据集名称不能为空");
        }
        if (req.getKbId() == null) {
            throw new BizException("请选择关联的知识库");
        }
        EvalDataset ds = new EvalDataset();
        ds.setTenantId(UserContext.tenantId());
        ds.setKbId(req.getKbId());
        ds.setName(req.getName().trim());
        ds.setDescription(req.getDescription());
        datasetMapper.insert(ds);
        return datasetMapper.findById(ds.getId(), ds.getTenantId());
    }

    /** 删除评测集：先删掉该评测集下所有题目，再删评测集本身 */
    public void deleteDataset(Long id) {
        EvalDataset ds = requireDataset(id);
        qaMapper.deleteByDataset(ds.getId());
        datasetMapper.delete(ds.getId(), ds.getTenantId());
    }

    // ---------------- QA ----------------

    /** 查询某个评测集下的全部 QA 题目（先校验评测集归属当前租户） */
    public List<EvalQa> listQas(Long datasetId) {
        requireDataset(datasetId);
        return qaMapper.listByDataset(datasetId);
    }

    /**
     * 新增一道评测题目：期望文档名、期望关键词在库里以 JSON 数组字符串存储，
     * 未传时默认存空数组 "[]"。
     */
    public EvalQa createQa(EvalQaRequest req) {
        EvalDataset ds = requireDataset(req.getDatasetId());
        if (!StringUtils.hasText(req.getQuestion())) {
            throw new BizException("问题不能为空");
        }
        EvalQa qa = new EvalQa();
        qa.setDatasetId(ds.getId());
        qa.setTenantId(ds.getTenantId());
        qa.setQuestion(req.getQuestion().trim());
        qa.setExpectedAnswer(req.getExpectedAnswer());
        qa.setExpectedDocNames(JsonUtil.toJson(req.getExpectedDocNames() == null ? List.of() : req.getExpectedDocNames()));
        qa.setExpectedKeywords(JsonUtil.toJson(req.getExpectedKeywords() == null ? List.of() : req.getExpectedKeywords()));
        qaMapper.insert(qa);
        return qaMapper.findById(qa.getId(), qa.getTenantId());
    }

    /** 修改评测题目：请求中为 null / 空白的字段保留原值，不做覆盖 */
    public EvalQa updateQa(Long id, EvalQaRequest req) {
        EvalQa qa = requireQa(id);
        if (StringUtils.hasText(req.getQuestion())) {
            qa.setQuestion(req.getQuestion().trim());
        }
        if (req.getExpectedAnswer() != null) {
            qa.setExpectedAnswer(req.getExpectedAnswer());
        }
        if (req.getExpectedDocNames() != null) {
            qa.setExpectedDocNames(JsonUtil.toJson(req.getExpectedDocNames()));
        }
        if (req.getExpectedKeywords() != null) {
            qa.setExpectedKeywords(JsonUtil.toJson(req.getExpectedKeywords()));
        }
        qaMapper.update(qa);
        return qaMapper.findById(id, qa.getTenantId());
    }

    /** 删除单道评测题目（带租户校验） */
    public void deleteQa(Long id) {
        EvalQa qa = requireQa(id);
        qaMapper.delete(id, qa.getTenantId());
    }

    // ---------------- 评测选项 ----------------

    /**
     * 返回评测页面需要的下拉选项与默认参数：
     * embeddingModels 来自 ka-knowledge（调用失败时降级为空列表），
     * strategies 是写死的四种分块策略，defaults 是默认的分块/检索参数。
     */
    public Map<String, Object> options() {
        List<ModelInfoDTO> models;
        try {
            var res = knowledgeClient.embeddingModels();
            models = res == null || res.getData() == null ? List.of() : res.getData();
        } catch (Exception e) {
            log.warn("获取 Embedding 模型列表失败：{}", e.getMessage());
            models = List.of();
        }
        List<Map<String, String>> strategies = List.of(
                Map.of("code", "recursive", "label", "递归分隔符"),
                Map.of("code", "sentence", "label", "按句分段"),
                Map.of("code", "fixed", "label", "固定长度"),
                Map.of("code", "qa", "label", "QA 问答对")
        );
        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put("chunkStrategy", "recursive");
        defaults.put("chunkSize", 500);
        defaults.put("chunkOverlap", 80);
        defaults.put("topK", 5);
        defaults.put("mode", "hybrid");
        defaults.put("vectorWeight", 0.6);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("embeddingModels", models);
        result.put("strategies", strategies);
        result.put("defaults", defaults);
        return result;
    }

    /**
     * 评测未指定 Embedding 模型时的默认值：
     * 取 ka-knowledge 返回的可用模型列表第一个（阿里云百炼 text-embedding-v3），
     * 获取失败则回退 text-embedding-v3。
     */
    private String defaultEmbeddingModel() {
        try {
            var res = knowledgeClient.embeddingModels();
            if (res != null && res.getData() != null && !res.getData().isEmpty()) {
                return res.getData().get(0).getName();
            }
        } catch (Exception e) {
            log.warn("获取默认 Embedding 模型失败：{}", e.getMessage());
        }
        return "text-embedding-v3";
    }

    // ---------------- 评测运行 ----------------

    /**
     * 执行一次完整评测（同步、阻塞直到跑完）：
     * 1. 记录评测参数到 t_eval_run（状态 RUNNING）；
     * 2. 调 ka-knowledge 用本次参数在内存中重建评测索引，拿到 indexKey；
     * 3. 逐题调用评测检索，按期望文档/关键词判定是否命中，统计各项指标；
     * 4. 把指标与逐题明细写回 t_eval_run（状态 DONE），异常则标记 FAILED。
     */
    public EvalRun runEval(RunRequest req) {
        AuthUser user = UserContext.require();
        EvalDataset ds = requireDataset(req.getDatasetId());
        List<EvalQa> qas = qaMapper.listByDataset(ds.getId());
        if (qas.isEmpty()) {
            throw new BizException("评测集暂无题目，请先添加 QA");
        }
        // 请求没传的参数统一取默认值：知识库沿用评测集绑定的，模型取 ka-knowledge 的第一个可用模型
        Long kbId = req.getKbId() != null ? req.getKbId() : ds.getKbId();
        String model = StringUtils.hasText(req.getEmbeddingModel()) ? req.getEmbeddingModel().trim() : defaultEmbeddingModel();
        String strategy = StringUtils.hasText(req.getChunkStrategy()) ? req.getChunkStrategy().trim() : "recursive";
        int chunkSize = req.getChunkSize() == null ? 500 : req.getChunkSize();
        int chunkOverlap = req.getChunkOverlap() == null ? 80 : req.getChunkOverlap();
        int topK = req.getTopK() == null ? 5 : Math.max(1, req.getTopK());
        String mode = StringUtils.hasText(req.getMode()) ? req.getMode().trim() : "hybrid";
        double vw = req.getVectorWeight() == null ? 0.6 : req.getVectorWeight();
        // 没给评测名称时自动拼一个：模型 · 策略(分块大小/重叠) · 检索模式
        String name = StringUtils.hasText(req.getName()) ? req.getName().trim()
                : model + " · " + strategy + "(" + chunkSize + "/" + chunkOverlap + ") · " + mode;

        // 先落一条 RUNNING 记录，后续无论成功失败都能在历史里看到这次评测
        EvalRun run = new EvalRun();
        run.setTenantId(user.getTenantId());
        run.setDatasetId(ds.getId());
        run.setKbId(kbId);
        run.setName(name);
        run.setEmbeddingModel(model);
        run.setChunkStrategy(strategy);
        run.setChunkSize(chunkSize);
        run.setChunkOverlap(chunkOverlap);
        run.setTopK(topK);
        run.setMode(mode);
        run.setVectorWeight(vw);
        run.setQaCount(qas.size());
        run.setStatus("RUNNING");
        run.setCreatedBy(user.getUserId());
        runMapper.insert(run);

        try {
            // 第一步：让 ka-knowledge 按本次参数在内存里重新切片+向量化，得到临时评测索引 indexKey
            BuildIndexReq br = new BuildIndexReq();
            br.setTenantId(user.getTenantId());
            br.setKbId(kbId);
            br.setEmbeddingModel(model);
            br.setChunkStrategy(strategy);
            br.setChunkSize(chunkSize);
            br.setChunkOverlap(chunkOverlap);
            var buildRes = knowledgeClient.buildIndex(br);
            if (buildRes == null || buildRes.getCode() != 200 || buildRes.getData() == null) {
                throw new BizException("构建评测索引失败：" + (buildRes == null ? "无响应" : buildRes.getMessage()));
            }
            Map<String, Object> bd = buildRes.getData();
            String indexKey = String.valueOf(bd.get("indexKey"));
            int chunkCount = bd.get("chunkCount") instanceof Number n ? n.intValue() : 0;
            int dim = bd.get("dim") instanceof Number n ? n.intValue() : 0;

            // 指标累加器：recallHits=有命中过的题数，top1Hits=第一条就命中的题数，
            // keywordHits=关键词命中的题数，rrSum=每题第一个命中排名的倒数和，latencySum=总耗时
            int recallHits = 0;
            int top1Hits = 0;
            int keywordHits = 0;
            double rrSum = 0;
            long latencySum = 0;
            List<Map<String, Object>> details = new ArrayList<>();

            // 第二步：逐题检索并打分
            for (EvalQa qa : qas) {
                EvalSearchReq sr = new EvalSearchReq();
                sr.setIndexKey(indexKey);
                sr.setQuery(qa.getQuestion());
                sr.setTopK(topK);
                sr.setMode(mode);
                sr.setVectorWeight(vw);
                long t0 = System.nanoTime();
                var srRes = knowledgeClient.evalSearch(sr);
                long ms = Math.max(0, (System.nanoTime() - t0) / 1_000_000);
                latencySum += ms;
                List<RetrievedChunk> hits = srRes == null || srRes.getData() == null ? List.of() : srRes.getData();

                List<String> expDocs = JsonUtil.parseStringList(qa.getExpectedDocNames());
                List<String> expKws = JsonUtil.parseStringList(qa.getExpectedKeywords());
                boolean recallHit = false;
                int firstRank = 0; // 第一个相关结果的排名（从 1 开始），0 表示没命中
                StringBuilder joined = new StringBuilder();
                List<Map<String, Object>> items = new ArrayList<>();
                for (int i = 0; i < hits.size(); i++) {
                    RetrievedChunk h = hits.get(i);
                    if (h.getContent() != null) {
                        joined.append(h.getContent()).append('\n');
                    }
                    // 相关性判定：优先看文档名是否在期望文档列表里，没有配置期望文档时再看关键词
                    boolean relevant = isRelevant(h, expDocs, expKws);
                    if (relevant) {
                        recallHit = true;
                        if (firstRank == 0) {
                            firstRank = i + 1;
                        }
                    }
                    // 每条检索结果都记录明细，方便前端逐题查看命中情况
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("rank", i + 1);
                    item.put("docName", h.getDocName());
                    item.put("chunkId", h.getChunkId());
                    item.put("score", h.getScore());
                    item.put("vectorScore", h.getVectorScore());
                    item.put("keywordScore", h.getKeywordScore());
                    item.put("relevant", relevant);
                    item.put("preview", truncate(h.getContent(), 150));
                    items.add(item);
                }
                // 关键词命中：把所有召回片段拼起来做不区分大小写的包含判断；
                // 题目没配关键词时退化为“召回命中即算关键词命中”
                String joinedLower = joined.toString().toLowerCase();
                boolean kwHit = expKws.isEmpty()
                        ? recallHit
                        : expKws.stream().anyMatch(k -> joinedLower.contains(k.toLowerCase()));
                if (recallHit) {
                    recallHits++;
                }
                if (firstRank == 1) {
                    top1Hits++;
                }
                if (firstRank > 0) {
                    rrSum += 1.0 / firstRank;
                }
                if (kwHit) {
                    keywordHits++;
                }

                Map<String, Object> d = new LinkedHashMap<>();
                d.put("qaId", qa.getId());
                d.put("question", qa.getQuestion());
                d.put("expectedAnswer", qa.getExpectedAnswer());
                d.put("expectedDocNames", expDocs);
                d.put("expectedKeywords", expKws);
                d.put("recallHit", recallHit);
                d.put("hitAt1", firstRank == 1);
                d.put("firstRank", firstRank);
                d.put("keywordHit", kwHit);
                d.put("latencyMs", ms);
                d.put("results", items);
                details.add(d);
            }

            // 第三步：汇总指标并写回评测记录
            int n = qas.size();
            run.setChunkCount(chunkCount);
            run.setQaCount(n);
            run.setRecallAtK(round4((double) recallHits / n));
            run.setHitRate(round4((double) top1Hits / n));
            run.setMrr(round4(rrSum / n));
            run.setKeywordHitRate(round4((double) keywordHits / n));
            run.setAvgLatencyMs((int) (latencySum / n));
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("indexKey", indexKey);
            detail.put("chunkCount", chunkCount);
            detail.put("dim", dim);
            detail.put("topK", topK);
            detail.put("mode", mode);
            detail.put("vectorWeight", vw);
            detail.put("questions", details);
            run.setDetail(JsonUtil.toJson(detail));
            runMapper.updateDone(run);
            log.info("评测完成 runId={} name={} recall@{}={} hit@1={} mrr={} kwHit={} avgLatency={}ms chunks={}",
                    run.getId(), name, topK, run.getRecallAtK(), run.getHitRate(), run.getMrr(),
                    run.getKeywordHitRate(), run.getAvgLatencyMs(), chunkCount);
            return runMapper.findById(run.getId(), user.getTenantId());
        } catch (Exception e) {
            // 任何环节失败都把记录标记为 FAILED 并保存错误信息，再向上抛出业务异常
            log.error("评测执行失败 runId={}", run.getId(), e);
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            runMapper.updateFailed(run.getId(), truncate(msg, 480));
            throw new BizException("评测执行失败：" + msg);
        }
    }

    /** 查询评测历史列表，datasetId 不为空时只查该评测集的记录 */
    public List<EvalRun> listRuns(Long datasetId) {
        return runMapper.list(UserContext.tenantId(), datasetId);
    }

    /** 查询单次评测详情，不存在抛 404 */
    public EvalRun getRun(Long id) {
        EvalRun run = runMapper.findById(id, UserContext.tenantId());
        if (run == null) {
            throw new BizException(404, "评测记录不存在");
        }
        return run;
    }

    /** 删除一条评测记录（带租户校验） */
    public void deleteRun(Long id) {
        EvalRun run = requireRun(id);
        runMapper.delete(run.getId(), run.getTenantId());
    }

    // ---------------- 看板 ----------------

    /**
     * 汇总评测看板数据（days 为反馈趋势天数，钳制在 1~90 之间）：
     * summary 总体指标、runs 最近 12 次已完成评测（按时间正序给图表用）、
     * modelCompare 按 Embedding 模型聚合对比、strategyCompare 按分块策略聚合对比、
     * feedbackTrend 每日赞/踩趋势、pendingStatus 待补充问答各状态数量。
     */
    public Map<String, Object> dashboard(int days) {
        Long tenantId = UserContext.tenantId();
        int d = Math.max(1, Math.min(90, days));

        // 只取最近 200 条评测记录，再筛出已完成的用于统计与对比
        List<EvalRun> all = runMapper.listRecent(tenantId, 200);
        List<EvalRun> done = all.stream().filter(r -> "DONE".equals(r.getStatus())).toList();

        // 所有已完成评测里的最高/平均 Recall@K
        double bestRecall = done.stream().mapToDouble(r -> r.getRecallAtK() == null ? 0 : r.getRecallAtK()).max().orElse(0);
        double avgRecall = done.stream().mapToDouble(r -> r.getRecallAtK() == null ? 0 : r.getRecallAtK()).average().orElse(0);

        // 反馈总数：赞 / 踩
        long up = 0;
        long down = 0;
        for (Map<String, Object> row : feedbackMapper.countByType(tenantId)) {
            long cnt = ((Number) row.get("cnt")).longValue();
            if ("UP".equals(String.valueOf(row.get("type")))) {
                up = cnt;
            } else if ("DOWN".equals(String.valueOf(row.get("type")))) {
                down = cnt;
            }
        }
        // 待补充问答各状态数量，先把三个状态预置为 0，再用数据库分组结果覆盖
        Map<String, Long> pendingStatus = new LinkedHashMap<>();
        pendingStatus.put("PENDING", 0L);
        pendingStatus.put("CONVERTED", 0L);
        pendingStatus.put("REJECTED", 0L);
        for (Map<String, Object> row : pendingQaMapper.countByStatus(tenantId)) {
            pendingStatus.put(String.valueOf(row.get("status")), ((Number) row.get("cnt")).longValue());
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("qaCount", qaMapper.countByTenant(tenantId));
        summary.put("datasetCount", datasetMapper.countByTenant(tenantId));
        summary.put("runCount", runMapper.countByTenant(tenantId));
        summary.put("bestRecall", round4(bestRecall));
        summary.put("avgRecall", round4(avgRecall));
        summary.put("feedbackUp", up);
        summary.put("feedbackDown", down);
        summary.put("pendingQaCount", pendingStatus.get("PENDING"));
        summary.put("convertedQaCount", pendingStatus.get("CONVERTED"));

        // 取最近 12 次已完成评测，反转成正序（旧 → 新），方便前端折线图按时间轴画
        List<EvalRun> chartRuns = new ArrayList<>(done.subList(0, Math.min(12, done.size())));
        Collections.reverse(chartRuns);
        // 把评测记录裁剪成图表需要的字段
        List<Map<String, Object>> runs = new ArrayList<>();
        for (EvalRun r : chartRuns) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("name", r.getName());
            m.put("embeddingModel", r.getEmbeddingModel());
            m.put("chunkStrategy", r.getChunkStrategy());
            m.put("chunkSize", r.getChunkSize());
            m.put("topK", r.getTopK());
            m.put("mode", r.getMode());
            m.put("chunkCount", r.getChunkCount());
            m.put("recallAtK", r.getRecallAtK());
            m.put("hitRate", r.getHitRate());
            m.put("mrr", r.getMrr());
            m.put("keywordHitRate", r.getKeywordHitRate());
            m.put("avgLatencyMs", r.getAvgLatencyMs());
            m.put("createdAt", r.getCreatedAt());
            runs.add(m);
        }

        // 按 Embedding 模型聚合
        Map<String, List<EvalRun>> byModel = done.stream().collect(Collectors.groupingBy(EvalRun::getEmbeddingModel));
        List<Map<String, Object>> modelCompare = new ArrayList<>();
        for (Map.Entry<String, List<EvalRun>> e : byModel.entrySet()) {
            modelCompare.add(aggregate(e.getKey(), e.getValue()));
        }
        // 按分块策略 + 分块大小聚合
        Map<String, List<EvalRun>> byStrategy = done.stream().collect(Collectors.groupingBy(
                r -> r.getChunkStrategy() + " · " + r.getChunkSize() + "/" + r.getChunkOverlap()));
        List<Map<String, Object>> strategyCompare = new ArrayList<>();
        for (Map.Entry<String, List<EvalRun>> e : byStrategy.entrySet()) {
            strategyCompare.add(aggregate(e.getKey(), e.getValue()));
        }

        // 反馈趋势（最近 d 天）：数据库只返回有反馈的日期，这里按天补齐缺失日期为 0
        LocalDate start = LocalDate.now().minusDays(d - 1L);
        LocalDateTime since = start.atStartOfDay();
        Map<String, long[]> trendMap = new LinkedHashMap<>();
        for (Map<String, Object> row : feedbackMapper.dailyTrend(tenantId, since)) {
            String day = String.valueOf(row.get("d"));
            long upCnt = row.get("up_cnt") == null ? 0 : ((Number) row.get("up_cnt")).longValue();
            long downCnt = row.get("down_cnt") == null ? 0 : ((Number) row.get("down_cnt")).longValue();
            trendMap.put(day, new long[]{upCnt, downCnt});
        }
        List<Map<String, Object>> feedbackTrend = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (int i = 0; i < d; i++) {
            String day = start.plusDays(i).format(fmt);
            long[] v = trendMap.getOrDefault(day, new long[]{0, 0});
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", day);
            m.put("up", v[0]);
            m.put("down", v[1]);
            feedbackTrend.add(m);
        }

        // 把状态数量 Map 转成列表，方便前端直接渲染
        List<Map<String, Object>> pendingStatusList = new ArrayList<>();
        for (Map.Entry<String, Long> e : pendingStatus.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", e.getKey());
            m.put("count", e.getValue());
            pendingStatusList.add(m);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("runs", runs);
        result.put("modelCompare", modelCompare);
        result.put("strategyCompare", strategyCompare);
        result.put("feedbackTrend", feedbackTrend);
        result.put("pendingStatus", pendingStatusList);
        return result;
    }

    /** 把一组评测记录聚合成一条对比数据：对 Recall@K、Hit@1、MRR 求平均，并记录参与评测次数 */
    private Map<String, Object> aggregate(String label, List<EvalRun> runs) {
        double recall = runs.stream().mapToDouble(r -> r.getRecallAtK() == null ? 0 : r.getRecallAtK()).average().orElse(0);
        double hit = runs.stream().mapToDouble(r -> r.getHitRate() == null ? 0 : r.getHitRate()).average().orElse(0);
        double mrr = runs.stream().mapToDouble(r -> r.getMrr() == null ? 0 : r.getMrr()).average().orElse(0);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("recallAtK", round4(recall));
        m.put("hitRate", round4(hit));
        m.put("mrr", round4(mrr));
        m.put("runs", runs.size());
        return m;
    }

    /**
     * 判断一条检索结果是否“相关”（即命中标准答案）：
     * 题目配置了期望文档名时，文档名在列表里就算命中（忽略大小写）；
     * 否则配置了期望关键词时，切片内容包含任一关键词就算命中；
     * 两者都没配置则一律视为不相关。
     */
    private boolean isRelevant(RetrievedChunk hit, List<String> expectedDocs, List<String> expectedKeywords) {
        String docName = hit.getDocName() == null ? "" : hit.getDocName().trim();
        if (!expectedDocs.isEmpty()) {
            return expectedDocs.stream().anyMatch(d -> d != null && d.trim().equalsIgnoreCase(docName));
        }
        if (!expectedKeywords.isEmpty()) {
            String content = hit.getContent() == null ? "" : hit.getContent().toLowerCase();
            return expectedKeywords.stream().anyMatch(k -> content.contains(k.toLowerCase()));
        }
        return false;
    }

    /** 校验评测集存在且属于当前租户，否则抛业务异常 */
    private EvalDataset requireDataset(Long id) {
        if (id == null) {
            throw new BizException("datasetId 不能为空");
        }
        EvalDataset ds = datasetMapper.findById(id, UserContext.tenantId());
        if (ds == null) {
            throw new BizException(404, "评测数据集不存在");
        }
        return ds;
    }

    /** 校验评测题目存在且属于当前租户，否则抛 404 */
    private EvalQa requireQa(Long id) {
        EvalQa qa = qaMapper.findById(id, UserContext.tenantId());
        if (qa == null) {
            throw new BizException(404, "评测题目不存在");
        }
        return qa;
    }

    /** 校验评测记录存在且属于当前租户，否则抛 404 */
    private EvalRun requireRun(Long id) {
        EvalRun run = runMapper.findById(id, UserContext.tenantId());
        if (run == null) {
            throw new BizException(404, "评测记录不存在");
        }
        return run;
    }

    /** 保留 4 位小数，指标统一用这个精度存储与展示 */
    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    /** 截断字符串到指定长度，超出部分用省略号代替；null 返回空串 */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
