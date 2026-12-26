package com.knowact.eval.service;

import com.knowact.common.context.AuthUser;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.result.PageResult;
import com.knowact.common.result.Result;
import com.knowact.eval.dto.ApproveRequest;
import com.knowact.eval.dto.FeedbackRequest;
import com.knowact.eval.dto.PendingQaUpdateRequest;
import com.knowact.eval.entity.Feedback;
import com.knowact.eval.entity.PendingQa;
import com.knowact.eval.feign.AiClient;
import com.knowact.eval.feign.KnowledgeClient;
import com.knowact.eval.feign.dto.MessageContextDTO;
import com.knowact.eval.feign.dto.QaDocReq;
import com.knowact.eval.mapper.FeedbackMapper;
import com.knowact.eval.mapper.PendingQaMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 反馈闭环：赞/踩 + 纠错标注 → 沉淀为待补充问答 → 审核通过后写入知识库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final FeedbackMapper feedbackMapper;
    private final PendingQaMapper pendingQaMapper;
    private final AiClient aiClient;
    private final KnowledgeClient knowledgeClient;

    public Feedback submit(FeedbackRequest req) {
        AuthUser user = UserContext.require();
        if (req.getMessageId() == null) {
            throw new BizException("messageId 不能为空");
        }
        String type = req.getType() == null ? "" : req.getType().trim().toUpperCase();
        if (!List.of("UP", "DOWN").contains(type)) {
            throw new BizException("反馈类型仅支持 UP / DOWN");
        }
        Feedback f = new Feedback();
        f.setTenantId(user.getTenantId());
        f.setMessageId(req.getMessageId());
        f.setUserId(user.getUserId());
        f.setUsername(user.getUsername());
        f.setType(type);
        f.setReason(req.getReason());
        f.setComment(req.getComment());
        f.setCorrectedAnswer(req.getCorrectedAnswer());
        f.setStatus("NEW");

        Long sessionId = req.getSessionId();
        String question = req.getQuestion();
        String answer = req.getAnswer();
        try {
            Result<MessageContextDTO> res = aiClient.messageContext(user.getTenantId(), req.getMessageId());
            MessageContextDTO ctx = res == null ? null : res.getData();
            if (ctx != null) {
                if (sessionId == null) {
                    sessionId = ctx.getSessionId();
                }
                if (!StringUtils.hasText(question)) {
                    question = ctx.getQuestion();
                }
                if (!StringUtils.hasText(answer)) {
                    answer = ctx.getAnswer();
                }
            }
        } catch (Exception e) {
            log.warn("查询消息上下文失败（将使用请求中的快照）：{}", e.getMessage());
        }
        f.setSessionId(sessionId);
        f.setQuestion(question);
        f.setAnswer(answer);
        feedbackMapper.upsert(f);
        return feedbackMapper.findByMessageAndUser(req.getMessageId(), user.getUserId());
    }

    public PageResult<Feedback> listFeedback(String type, String status, int page, int size) {
        Long tenantId = UserContext.tenantId();
        int offset = Math.max(0, (page - 1) * size);
        return PageResult.of(feedbackMapper.count(tenantId, type, status),
                feedbackMapper.list(tenantId, type, status, offset, size));
    }

    public Feedback ignoreFeedback(Long id) {
        Feedback f = requireFeedback(id);
        feedbackMapper.updateStatus(f.getId(), f.getTenantId(), "IGNORED");
        return feedbackMapper.findById(id, f.getTenantId());
    }

    /** 将反馈（踩 + 纠错）沉淀为待补充问答 */
    public PendingQa promoteToPendingQa(Long feedbackId, Long kbId) {
        Feedback f = requireFeedback(feedbackId);
        PendingQa exists = pendingQaMapper.findByFeedbackId(feedbackId, f.getTenantId());
        if (exists != null) {
            return exists;
        }
        if (!StringUtils.hasText(f.getQuestion())) {
            throw new BizException("该反馈缺少用户问题，无法沉淀为问答");
        }
        String answer = StringUtils.hasText(f.getCorrectedAnswer()) ? f.getCorrectedAnswer()
                : (StringUtils.hasText(f.getComment()) ? f.getComment() : f.getAnswer());
        if (!StringUtils.hasText(answer)) {
            throw new BizException("缺少可用于沉淀的答案内容");
        }
        PendingQa qa = new PendingQa();
        qa.setTenantId(f.getTenantId());
        qa.setKbId(kbId);
        qa.setQuestion(f.getQuestion());
        qa.setAnswer(answer);
        qa.setSourceFeedbackId(f.getId());
        qa.setStatus("PENDING");
        pendingQaMapper.insert(qa);
        feedbackMapper.updateStatus(f.getId(), f.getTenantId(), "PROMOTED");
        return pendingQaMapper.findById(qa.getId(), f.getTenantId());
    }

    // ---------------- 待补充问答 ----------------

    public PageResult<PendingQa> listPending(String status, int page, int size) {
        Long tenantId = UserContext.tenantId();
        int offset = Math.max(0, (page - 1) * size);
        return PageResult.of(pendingQaMapper.count(tenantId, status),
                pendingQaMapper.list(tenantId, status, offset, size));
    }

    public PendingQa updatePending(Long id, PendingQaUpdateRequest req) {
        PendingQa qa = requirePending(id);
        String question = StringUtils.hasText(req.getQuestion()) ? req.getQuestion().trim() : qa.getQuestion();
        String answer = StringUtils.hasText(req.getAnswer()) ? req.getAnswer().trim() : qa.getAnswer();
        Long kbId = req.getKbId() != null ? req.getKbId() : qa.getKbId();
        pendingQaMapper.updateContent(id, qa.getTenantId(), question, answer, kbId);
        return pendingQaMapper.findById(id, qa.getTenantId());
    }

    /** 审核通过：写入知识库（由 ka-knowledge 生成 QA 文档并向量化入库） */
    public Map<String, Object> approvePending(Long id, ApproveRequest req) {
        PendingQa qa = requirePending(id);
        if ("CONVERTED".equals(qa.getStatus())) {
            throw new BizException("该问答已写入知识库，请勿重复操作");
        }
        Long kbId = req != null && req.getKbId() != null ? req.getKbId() : qa.getKbId();
        if (kbId == null) {
            throw new BizException("请选择要写入的目标知识库");
        }
        QaDocReq docReq = new QaDocReq();
        docReq.setTenantId(qa.getTenantId());
        docReq.setKbId(kbId);
        docReq.setQuestion(qa.getQuestion());
        docReq.setAnswer(qa.getAnswer());
        Result<Map<String, Object>> res;
        try {
            res = knowledgeClient.createQaDoc(docReq);
        } catch (Exception e) {
            throw new BizException("调用知识库服务失败：" + e.getMessage());
        }
        if (res == null || res.getCode() != 200 || res.getData() == null) {
            throw new BizException("写入知识库失败：" + (res == null ? "无响应" : res.getMessage()));
        }
        Map<String, Object> d = res.getData();
        Long docId = d.get("docId") instanceof Number n ? n.longValue() : null;
        pendingQaMapper.markConverted(id, qa.getTenantId(), kbId, docId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pendingQa", pendingQaMapper.findById(id, qa.getTenantId()));
        result.put("docId", docId);
        result.put("docName", d.get("docName"));
        result.put("chunkCount", d.get("chunkCount"));
        result.put("status", d.get("status"));
        return result;
    }

    public PendingQa rejectPending(Long id) {
        PendingQa qa = requirePending(id);
        pendingQaMapper.updateStatus(id, qa.getTenantId(), "REJECTED");
        return pendingQaMapper.findById(id, qa.getTenantId());
    }

    private Feedback requireFeedback(Long id) {
        Feedback f = feedbackMapper.findById(id, UserContext.tenantId());
        if (f == null) {
            throw new BizException(404, "反馈记录不存在");
        }
        return f;
    }

    private PendingQa requirePending(Long id) {
        PendingQa qa = pendingQaMapper.findById(id, UserContext.tenantId());
        if (qa == null) {
            throw new BizException(404, "待补充问答不存在");
        }
        return qa;
    }
}
