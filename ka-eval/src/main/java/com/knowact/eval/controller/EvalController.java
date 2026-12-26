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

@RestController
@RequestMapping("/api/eval")
@RequiredArgsConstructor
public class EvalController {

    private final EvalService evalService;
    private final FeedbackService feedbackService;

    // ---------------- 评测集 ----------------

    @GetMapping("/datasets")
    public Result<List<EvalDataset>> datasets(@RequestParam(required = false) Long kbId) {
        return Result.ok(evalService.listDatasets(kbId));
    }

    @PostMapping("/datasets")
    public Result<EvalDataset> createDataset(@RequestBody DatasetRequest req) {
        return Result.ok(evalService.createDataset(req));
    }

    @DeleteMapping("/datasets/{id}")
    public Result<Void> deleteDataset(@PathVariable Long id) {
        evalService.deleteDataset(id);
        return Result.ok();
    }

    @GetMapping("/datasets/{id}/qas")
    public Result<List<EvalQa>> qas(@PathVariable Long id) {
        return Result.ok(evalService.listQas(id));
    }

    @PostMapping("/qas")
    public Result<EvalQa> createQa(@RequestBody EvalQaRequest req) {
        return Result.ok(evalService.createQa(req));
    }

    @PutMapping("/qas/{id}")
    public Result<EvalQa> updateQa(@PathVariable Long id, @RequestBody EvalQaRequest req) {
        return Result.ok(evalService.updateQa(id, req));
    }

    @DeleteMapping("/qas/{id}")
    public Result<Void> deleteQa(@PathVariable Long id) {
        evalService.deleteQa(id);
        return Result.ok();
    }

    // ---------------- 评测运行 ----------------

    @GetMapping("/options")
    public Result<Map<String, Object>> options() {
        return Result.ok(evalService.options());
    }

    @PostMapping("/runs")
    public Result<EvalRun> run(@RequestBody RunRequest req) {
        return Result.ok(evalService.runEval(req));
    }

    @GetMapping("/runs")
    public Result<List<EvalRun>> runs(@RequestParam(required = false) Long datasetId) {
        return Result.ok(evalService.listRuns(datasetId));
    }

    @GetMapping("/runs/{id}")
    public Result<EvalRun> runDetail(@PathVariable Long id) {
        return Result.ok(evalService.getRun(id));
    }

    @DeleteMapping("/runs/{id}")
    public Result<Void> deleteRun(@PathVariable Long id) {
        evalService.deleteRun(id);
        return Result.ok();
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard(@RequestParam(defaultValue = "14") int days) {
        return Result.ok(evalService.dashboard(days));
    }

    // ---------------- 反馈闭环 ----------------

    @PostMapping("/feedback")
    public Result<Feedback> submitFeedback(@RequestBody FeedbackRequest req) {
        return Result.ok(feedbackService.submit(req));
    }

    @GetMapping("/feedback")
    public Result<PageResult<Feedback>> feedbackList(@RequestParam(required = false) String type,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(feedbackService.listFeedback(type, status, page, size));
    }

    @PostMapping("/feedback/{id}/ignore")
    public Result<Feedback> ignoreFeedback(@PathVariable Long id) {
        return Result.ok(feedbackService.ignoreFeedback(id));
    }

    @PostMapping("/feedback/{id}/promote")
    public Result<PendingQa> promote(@PathVariable Long id, @RequestBody(required = false) PromoteRequest req) {
        return Result.ok(feedbackService.promoteToPendingQa(id, req == null ? null : req.getKbId()));
    }

    @GetMapping("/pending-qas")
    public Result<PageResult<PendingQa>> pendingList(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(feedbackService.listPending(status, page, size));
    }

    @PutMapping("/pending-qas/{id}")
    public Result<PendingQa> updatePending(@PathVariable Long id, @RequestBody PendingQaUpdateRequest req) {
        return Result.ok(feedbackService.updatePending(id, req));
    }

    @PostMapping("/pending-qas/{id}/approve")
    public Result<Map<String, Object>> approvePending(@PathVariable Long id, @RequestBody(required = false) ApproveRequest req) {
        return Result.ok(feedbackService.approvePending(id, req));
    }

    @PostMapping("/pending-qas/{id}/reject")
    public Result<PendingQa> rejectPending(@PathVariable Long id) {
        return Result.ok(feedbackService.rejectPending(id));
    }
}
