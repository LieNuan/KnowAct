package com.knowact.eval.controller;

import com.knowact.common.result.PageResult;
import com.knowact.common.result.Result;
import com.knowact.eval.dto.ApproveRequest;
import com.knowact.eval.dto.DatasetRequest;
import com.knowact.eval.dto.EvalQaRequest;
import com.knowact.eval.dto.FeedbackRequest;
import com.knowact.eval.dto.PendingQaUpdateRequest;
import com.knowact.eval.dto.PromoteRequest;
import com.knowact.eval.dto.RunRequest;
import com.knowact.eval.entity.EvalDataset;
import com.knowact.eval.entity.EvalQa;
import com.knowact.eval.entity.EvalRun;
import com.knowact.eval.entity.Feedback;
import com.knowact.eval.entity.PendingQa;
import com.knowact.eval.service.EvalService;
import com.knowact.eval.service.FeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * ka-eval 对外接口入口，统一前缀 /api/eval，由网关转发并完成登录校验。
 * 分三大块：评测集/QA 管理、评测运行与看板、反馈闭环（反馈 → 待补充问答 → 入库）。
 * 所有接口都通过 UserContext 取当前租户，实现租户隔离。
 */
@RestController
@RequestMapping("/api/eval")
@RequiredArgsConstructor
public class EvalController {

    private final EvalService evalService;
    private final FeedbackService feedbackService;

    // ---------------- 评测集 ----------------

    /** 查询评测集列表，可选按知识库 kbId 过滤 */
    @GetMapping("/datasets")
    public Result<List<EvalDataset>> datasets(@RequestParam(required = false) Long kbId) {
        return Result.ok(evalService.listDatasets(kbId));
    }

    /** 新建评测集（绑定一个知识库） */
    @PostMapping("/datasets")
    public Result<EvalDataset> createDataset(@RequestBody DatasetRequest req) {
        return Result.ok(evalService.createDataset(req));
    }

    /** 删除评测集，同时级联删除其下全部 QA 题目 */
    @DeleteMapping("/datasets/{id}")
    public Result<Void> deleteDataset(@PathVariable Long id) {
        evalService.deleteDataset(id);
        return Result.ok();
    }

    /** 查询某个评测集下的全部 QA 题目 */
    @GetMapping("/datasets/{id}/qas")
    public Result<List<EvalQa>> qas(@PathVariable Long id) {
        return Result.ok(evalService.listQas(id));
    }

    /** 新增一道评测题目（问题 + 期望文档/关键词） */
    @PostMapping("/qas")
    public Result<EvalQa> createQa(@RequestBody EvalQaRequest req) {
        return Result.ok(evalService.createQa(req));
    }

    /** 修改评测题目，请求里为 null 的字段保留原值 */
    @PutMapping("/qas/{id}")
    public Result<EvalQa> updateQa(@PathVariable Long id, @RequestBody EvalQaRequest req) {
        return Result.ok(evalService.updateQa(id, req));
    }

    /** 删除单道评测题目 */
    @DeleteMapping("/qas/{id}")
    public Result<Void> deleteQa(@PathVariable Long id) {
        evalService.deleteQa(id);
        return Result.ok();
    }

    // ---------------- 评测运行 ----------------

    /** 获取评测页面的可选项：可用 Embedding 模型、分块策略、默认参数 */
    @GetMapping("/options")
    public Result<Map<String, Object>> options() {
        return Result.ok(evalService.options());
    }

    /**
     * 发起一次评测（同步执行）：按指定模型/分块策略重建内存索引，逐题检索并计算指标，
     * 结果写入 t_eval_run 后返回完整评测记录。
     */
    @PostMapping("/runs")
    public Result<EvalRun> run(@RequestBody RunRequest req) {
        return Result.ok(evalService.runEval(req));
    }

    /** 查询评测历史列表，可选按评测集 datasetId 过滤 */
    @GetMapping("/runs")
    public Result<List<EvalRun>> runs(@RequestParam(required = false) Long datasetId) {
        return Result.ok(evalService.listRuns(datasetId));
    }

    /** 查询单次评测详情（包含逐题命中明细 detail JSON） */
    @GetMapping("/runs/{id}")
    public Result<EvalRun> runDetail(@PathVariable Long id) {
        return Result.ok(evalService.getRun(id));
    }

    /** 删除一条评测记录 */
    @DeleteMapping("/runs/{id}")
    public Result<Void> deleteRun(@PathVariable Long id) {
        evalService.deleteRun(id);
        return Result.ok();
    }

    /** 评测看板数据：汇总指标、最近评测、模型对比、分块策略对比、反馈趋势（默认最近 14 天） */
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard(@RequestParam(defaultValue = "14") int days) {
        return Result.ok(evalService.dashboard(days));
    }

    // ---------------- 反馈闭环 ----------------

    /** 提交用户反馈（赞/踩，可带纠错答案）；同一用户对同一消息重复提交会覆盖更新 */
    @PostMapping("/feedback")
    public Result<Feedback> submitFeedback(@RequestBody FeedbackRequest req) {
        return Result.ok(feedbackService.submit(req));
    }

    /** 分页查询反馈列表，可按类型（UP/DOWN）和状态（NEW/PROMOTED/IGNORED）过滤 */
    @GetMapping("/feedback")
    public Result<PageResult<Feedback>> feedbackList(@RequestParam(required = false) String type,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(feedbackService.listFeedback(type, status, page, size));
    }

    /** 忽略一条反馈（状态改为 IGNORED） */
    @PostMapping("/feedback/{id}/ignore")
    public Result<Feedback> ignoreFeedback(@PathVariable Long id) {
        return Result.ok(feedbackService.ignoreFeedback(id));
    }

    /** 把一条反馈沉淀为待补充问答（状态 PROMOTED → PENDING），kbId 可选 */
    @PostMapping("/feedback/{id}/promote")
    public Result<PendingQa> promote(@PathVariable Long id, @RequestBody(required = false) PromoteRequest req) {
        return Result.ok(feedbackService.promoteToPendingQa(id, req == null ? null : req.getKbId()));
    }

    /** 分页查询待补充问答列表，可按状态（PENDING/CONVERTED/REJECTED）过滤 */
    @GetMapping("/pending-qas")
    public Result<PageResult<PendingQa>> pendingList(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(feedbackService.listPending(status, page, size));
    }

    /** 编辑待补充问答的内容（问题、答案、目标知识库） */
    @PutMapping("/pending-qas/{id}")
    public Result<PendingQa> updatePending(@PathVariable Long id, @RequestBody PendingQaUpdateRequest req) {
        return Result.ok(feedbackService.updatePending(id, req));
    }

    /** 审核通过：调用 ka-knowledge 把该问答生成 QA 文档并向量化写入知识库 */
    @PostMapping("/pending-qas/{id}/approve")
    public Result<Map<String, Object>> approvePending(@PathVariable Long id, @RequestBody(required = false) ApproveRequest req) {
        return Result.ok(feedbackService.approvePending(id, req));
    }

    /** 驳回一条待补充问答（状态改为 REJECTED） */
    @PostMapping("/pending-qas/{id}/reject")
    public Result<PendingQa> rejectPending(@PathVariable Long id) {
        return Result.ok(feedbackService.rejectPending(id));
    }
}
