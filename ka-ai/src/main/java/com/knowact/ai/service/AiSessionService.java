package com.knowact.ai.service;

import com.knowact.ai.dto.Citation;
import com.knowact.ai.dto.MessageContextVO;
import com.knowact.ai.dto.MessageVO;
import com.knowact.ai.dto.ToolInvocation;
import com.knowact.ai.dto.ToolUpdateRequest;
import com.knowact.ai.entity.AiMessage;
import com.knowact.ai.entity.AiSession;
import com.knowact.ai.entity.AiTool;
import com.knowact.ai.entity.AiToolLog;
import com.knowact.ai.mapper.AiMessageMapper;
import com.knowact.ai.mapper.AiSessionMapper;
import com.knowact.ai.mapper.AiToolLogMapper;
import com.knowact.ai.mapper.AiToolMapper;
import com.knowact.common.context.AuthUser;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.result.PageResult;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 会话管理服务：会话列表/详情/消息/删除、统计看板、工具配置与调用日志、消息上下文查询
 */
@Service
@RequiredArgsConstructor
public class AiSessionService {

    private final AiSessionMapper sessionMapper;
    private final AiMessageMapper messageMapper;
    private final AiToolMapper toolMapper;
    private final AiToolLogMapper toolLogMapper;
    private final SessionMemoryService memoryService;

    @Value("${knowact.rag.confidence-threshold:0.45}")
    private double confidenceThreshold;

    /** 会话列表：普通用户只看自己的，ADMIN/AGENT 看本租户全部 */
    public PageResult<AiSession> listSessions(String keyword, int page, int size) {
        AuthUser user = UserContext.require();
        // USER 角色强制按 userId 过滤；管理员/客服传 null 表示不限制用户
        Long userId = "USER".equalsIgnoreCase(user.getRole()) ? user.getUserId() : null;
        int offset = Math.max(0, (page - 1) * size);
        List<AiSession> rows = sessionMapper.list(user.getTenantId(), userId, keyword, offset, size);
        long total = sessionMapper.count(user.getTenantId(), userId, keyword);
        return PageResult.of(total, rows);
    }

    public Map<String, Object> getSessionDetail(Long sessionId) {
        AuthUser user = UserContext.require();
        AiSession session = requireSession(sessionId, user);
        List<MessageVO> messages = new ArrayList<>();
        for (AiMessage m : messageMapper.listBySession(sessionId)) {
            messages.add(toVO(m));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("session", session);
        result.put("messages", messages);
        return result;
    }

    public List<MessageVO> listMessages(Long sessionId) {
        AuthUser user = UserContext.require();
        requireSession(sessionId, user);
        List<MessageVO> messages = new ArrayList<>();
        for (AiMessage m : messageMapper.listBySession(sessionId)) {
            messages.add(toVO(m));
        }
        return messages;
    }

    /** 删除会话：先删消息、再删会话，最后清理 Redis 最近上下文缓存 */
    public void deleteSession(Long sessionId) {
        AuthUser user = UserContext.require();
        AiSession session = requireSession(sessionId, user);
        if ("USER".equalsIgnoreCase(user.getRole()) && !session.getUserId().equals(user.getUserId())) {
            throw new BizException(403, "无权删除该会话");
        }
        messageMapper.deleteBySession(sessionId);
        sessionMapper.delete(sessionId, user.getTenantId());
        memoryService.evict(sessionId);
    }

    /** 监控看板统计：会话数、消息数、平均置信度、低置信条数、工具调用次数 */
    public Map<String, Object> stats() {
        Long tenantId = UserContext.tenantId();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionCount", sessionMapper.countByTenant(tenantId));
        result.put("messageCount", messageMapper.countByTenant(tenantId));
        result.put("todayMessages", messageMapper.countToday(tenantId));
        double avg = messageMapper.avgConfidence(tenantId);
        result.put("avgConfidence", Math.round(avg * 10000.0) / 10000.0);
        result.put("lowConfidenceCount", messageMapper.countLowConfidence(tenantId, confidenceThreshold));
        result.put("confidenceThreshold", confidenceThreshold);
        result.put("toolCallCount", toolLogMapper.count(tenantId));
        result.put("todayToolCalls", toolLogMapper.countToday(tenantId));
        return result;
    }

    public List<AiTool> listTools() {
        UserContext.require();
        return toolMapper.listAll();
    }

    /** 修改工具的启用/白名单开关，未传的字段保留原值 */
    public AiTool updateTool(Long id, ToolUpdateRequest req) {
        UserContext.require();
        AiTool tool = toolMapper.findById(id);
        if (tool == null) {
            throw new BizException(404, "工具不存在");
        }
        int enabled = req.getEnabled() == null ? tool.getEnabled() : (req.getEnabled() != 0 ? 1 : 0);
        int whitelisted = req.getWhitelisted() == null ? tool.getWhitelisted() : (req.getWhitelisted() != 0 ? 1 : 0);
        toolMapper.update(id, enabled, whitelisted);
        return toolMapper.findById(id);
    }

    public PageResult<AiToolLog> listToolLogs(int page, int size) {
        Long tenantId = UserContext.tenantId();
        int offset = Math.max(0, (page - 1) * size);
        return PageResult.of(toolLogMapper.count(tenantId), toolLogMapper.list(tenantId, offset, size));
    }

    /** 内部接口：按消息 ID 找到该助手回答及其前面最近一条用户问题，供 ka-eval 沉淀反馈用 */
    public MessageContextVO messageContext(Long tenantId, Long messageId) {
        AiMessage message = messageMapper.findById(messageId, tenantId);
        if (message == null) {
            throw new BizException(404, "消息不存在");
        }
        AiMessage questionMsg = messageMapper.findLastUserBefore(message.getSessionId(), message.getId());
        MessageContextVO vo = new MessageContextVO();
        vo.setMessageId(message.getId());
        vo.setSessionId(message.getSessionId());
        vo.setUserId(message.getUserId());
        vo.setQuestion(questionMsg == null ? null : questionMsg.getContent());
        vo.setAnswer(message.getContent());
        vo.setConfidence(message.getConfidence());
        vo.setNeedHuman(message.getNeedHuman() != null && message.getNeedHuman() == 1);
        vo.setTicketNo(message.getTicketNo());
        return vo;
    }

    private AiSession requireSession(Long sessionId, AuthUser user) {
        AiSession session = sessionMapper.findById(sessionId, user.getTenantId());
        if (session == null) {
            throw new BizException(404, "会话不存在");
        }
        return session;
    }

    private MessageVO toVO(AiMessage m) {
        MessageVO vo = new MessageVO();
        vo.setId(m.getId());
        vo.setSessionId(m.getSessionId());
        vo.setRole(m.getRole());
        vo.setContent(m.getContent());
        vo.setCitations(parseCitations(m.getCitations()));
        vo.setToolCalls(parseToolCalls(m.getToolCalls()));
        vo.setConfidence(m.getConfidence());
        vo.setNeedHuman(m.getNeedHuman() != null && m.getNeedHuman() == 1);
        vo.setTicketId(m.getTicketId());
        vo.setTicketNo(m.getTicketNo());
        vo.setLatencyMs(m.getLatencyMs());
        vo.setCreatedAt(m.getCreatedAt());
        return vo;
    }

    private List<Citation> parseCitations(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JsonUtil.parseList(json, Citation.class);
        } catch (Exception e) {
            return null;
        }
    }

    private List<ToolInvocation> parseToolCalls(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JsonUtil.parseList(json, ToolInvocation.class);
        } catch (Exception e) {
            return null;
        }
    }
}
