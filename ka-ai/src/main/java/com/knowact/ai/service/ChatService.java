package com.knowact.ai.service;

import com.knowact.ai.dto.ChatRequest;
import com.knowact.ai.dto.Citation;
import com.knowact.ai.dto.ToolInvocation;
import com.knowact.ai.entity.AiMessage;
import com.knowact.ai.entity.AiSession;
import com.knowact.ai.feign.KnowledgeClient;
import com.knowact.ai.feign.TicketClient;
import com.knowact.ai.feign.dto.CreateTicketReq;
import com.knowact.ai.feign.dto.RetrieveReq;
import com.knowact.ai.feign.dto.RetrievedChunk;
import com.knowact.ai.feign.dto.TicketDTO;
import com.knowact.ai.mapper.AiMessageMapper;
import com.knowact.ai.mapper.AiSessionMapper;
import com.knowact.ai.tool.ToolCallState;
import com.knowact.ai.tool.ToolRegistry;
import com.knowact.common.context.AuthUser;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * RAG 问答核心：
 * 混合检索 → 引用溯源 → SSE 逐字输出 → Spring AI Function Calling(白名单工具) → 置信度评估 → 低置信/转人工建单 → 双表+Redis 会话记忆
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatClient.Builder chatClientBuilder;
    private final AiSessionMapper sessionMapper;
    private final AiMessageMapper messageMapper;
    private final SessionMemoryService memoryService;
    private final KnowledgeClient knowledgeClient;
    private final TicketClient ticketClient;
    private final ToolRegistry toolRegistry;
    private final ConfidenceEvaluator confidenceEvaluator;

    @Value("${knowact.rag.top-k:5}")
    private int topK;
    @Value("${knowact.rag.min-score:0.16}")
    private double minScore;
    @Value("${knowact.rag.vector-weight:0.6}")
    private double vectorWeight;
    @Value("${knowact.rag.confidence-threshold:0.45}")
    private double confidenceThreshold;

    @Resource(name = "chatExecutor")
    private ThreadPoolTaskExecutor chatExecutor;

    public SseEmitter streamChat(ChatRequest req) {
        AuthUser user = UserContext.require();
        SseEmitter emitter = new SseEmitter(180_000L);
        AtomicBoolean closed = new AtomicBoolean(false);
        emitter.onCompletion(() -> closed.set(true));
        emitter.onTimeout(() -> {
            closed.set(true);
            emitter.complete();
        });
        emitter.onError(e -> closed.set(true));
        chatExecutor.execute(() -> runChat(user, req, emitter, closed));
        return emitter;
    }

    private void runChat(AuthUser user, ChatRequest req, SseEmitter emitter, AtomicBoolean closed) {
        long start = System.currentTimeMillis();
        AiSession session = null;
        AiMessage userMsg = null;
        try {
            String message = req.getMessage() == null ? "" : req.getMessage().trim();
            if (message.isEmpty()) {
                sendEvent(emitter, "error", err("问题不能为空"), closed);
                emitter.complete();
                return;
            }
            if (message.length() > 2000) {
                sendEvent(emitter, "error", err("问题过长，请控制在 2000 字以内"), closed);
                emitter.complete();
                return;
            }

            // 会话与历史记忆
            List<AiMessage> history = new ArrayList<>();
            if (req.getSessionId() != null) {
                session = sessionMapper.findById(req.getSessionId(), user.getTenantId());
                if (session == null) {
                    sendEvent(emitter, "error", err("会话不存在"), closed);
                    emitter.complete();
                    return;
                }
                if (!session.getUserId().equals(user.getUserId())) {
                    sendEvent(emitter, "error", err("无权访问该会话"), closed);
                    emitter.complete();
                    return;
                }
                history = memoryService.loadRecent(session.getId());
            } else {
                session = new AiSession();
                session.setTenantId(user.getTenantId());
                session.setUserId(user.getUserId());
                session.setUsername(user.getUsername());
                session.setTitle(truncate(message.replace("\n", " "), 36));
                session.setChannel("WEB");
                sessionMapper.insert(session);
            }

            // 保存用户消息
            userMsg = new AiMessage();
            userMsg.setSessionId(session.getId());
            userMsg.setTenantId(user.getTenantId());
            userMsg.setUserId(user.getUserId());
            userMsg.setRole("USER");
            userMsg.setContent(message);
            userMsg.setNeedHuman(0);
            userMsg.setLatencyMs(0);
            messageMapper.insert(userMsg);

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("sessionId", session.getId());
            meta.put("userMessageId", userMsg.getId());
            meta.put("title", session.getTitle());
            sendEvent(emitter, "meta", meta, closed);

            // 1. 混合检索（向量 + 关键词）
            List<Citation> citations = new ArrayList<>();
            List<RetrievedChunk> retrieved = retrieve(user.getTenantId(), req.getKbIds(), message);
            int index = 1;
            for (RetrievedChunk c : retrieved) {
                citations.add(new Citation(index++, c.getChunkId(), c.getDocId(), c.getDocName(), c.getKbId(),
                        c.getContent(), c.getScore(), c.getVectorScore(), c.getKeywordScore(), false));
            }
            sendEvent(emitter, "citations", citations, closed);

            // 2. 白名单工具与 ToolContext
            boolean useTools = req.getUseTools() == null || req.getUseTools();
            List<ToolCallback> callbacks = useTools ? toolRegistry.whitelistedCallbacks() : List.of();
            ToolCallState state = new ToolCallState();
            Map<String, Object> toolCtx = new HashMap<>();
            toolCtx.put("tenantId", user.getTenantId());
            toolCtx.put("userId", user.getUserId());
            toolCtx.put("username", user.getUsername());
            toolCtx.put("sessionId", session.getId());
            toolCtx.put("kbIds", req.getKbIds() == null ? List.of() : req.getKbIds());
            toolCtx.put("question", message);
            toolCtx.put("state", state);

            // 3. 组装历史消息 + 当前问题
            List<Message> messages = new ArrayList<>();
            for (AiMessage h : history) {
                if (h.getContent() == null || h.getContent().isBlank()) {
                    continue;
                }
                String content = h.getContent().length() > 1500 ? h.getContent().substring(0, 1500) + "…" : h.getContent();
                if ("USER".equals(h.getRole())) {
                    messages.add(new UserMessage(content));
                } else if ("ASSISTANT".equals(h.getRole())) {
                    messages.add(new AssistantMessage(content));
                }
            }
            messages.add(new UserMessage(message));

            ChatClient.ChatClientRequestSpec spec = chatClientBuilder.build().prompt()
                    .system(buildSystemPrompt(citations))
                    .messages(messages);
            if (!callbacks.isEmpty()) {
                spec = spec.toolCallbacks(callbacks).toolContext(toolCtx);
            }

            // 4. SSE 流式逐字输出
            StringBuilder answerBuf = new StringBuilder();
            spec.stream().content()
                    .doOnNext(token -> {
                        if (token == null || token.isEmpty()) {
                            return;
                        }
                        answerBuf.append(token);
                        sendEvent(emitter, "delta", Map.of("t", token), closed);
                    })
                    .blockLast();

            String answer = answerBuf.toString().trim();
            if (answer.isEmpty()) {
                answer = "抱歉，我暂时无法回答这个问题，已为您准备转人工服务。";
                sendEvent(emitter, "delta", Map.of("t", answer), closed);
            }

            // 5. 引用溯源标注 + 置信度
            boolean hasUsedCitation = false;
            for (Citation c : citations) {
                boolean used = answer.contains("[" + c.getIndex() + "]");
                c.setUsed(used);
                hasUsedCitation = hasUsedCitation || used;
            }
            boolean toolSuccess = state.getInvocations().stream().anyMatch(ToolInvocation::isSuccess);
            double confidence = confidenceEvaluator.evaluate(message, answer, citations, toolSuccess, hasUsedCitation);
            boolean needHuman = confidence < confidenceThreshold;

            // 6. 低置信自动创建人工工单（若模型已通过 create_ticket 建单则复用）
            TicketDTO ticket = state.getCreatedTicket();
            if (needHuman && ticket == null) {
                ticket = autoCreateTicket(user, session.getId(), userMsg.getId(), message, answer, confidence);
            }

            // 7. 持久化回答 + 刷新会话统计 + 更新 Redis 最近上下文
            int latency = (int) (System.currentTimeMillis() - start);
            AiMessage assistantMsg = new AiMessage();
            assistantMsg.setSessionId(session.getId());
            assistantMsg.setTenantId(user.getTenantId());
            assistantMsg.setUserId(user.getUserId());
            assistantMsg.setRole("ASSISTANT");
            assistantMsg.setContent(answer);
            assistantMsg.setCitations(citations.isEmpty() ? null : JsonUtil.toJson(citations));
            assistantMsg.setToolCalls(state.getInvocations().isEmpty() ? null : JsonUtil.toJson(state.getInvocations()));
            assistantMsg.setConfidence(confidence);
            assistantMsg.setNeedHuman(needHuman ? 1 : 0);
            assistantMsg.setTicketId(ticket == null ? null : ticket.getId());
            assistantMsg.setTicketNo(ticket == null ? null : ticket.getTicketNo());
            assistantMsg.setLatencyMs(latency);
            messageMapper.insert(assistantMsg);
            sessionMapper.refreshStats(session.getId());
            memoryService.append(session.getId(), userMsg, assistantMsg);

            Map<String, Object> done = new LinkedHashMap<>();
            done.put("sessionId", session.getId());
            done.put("messageId", assistantMsg.getId());
            done.put("confidence", confidence);
            done.put("needHuman", needHuman);
            done.put("ticketId", ticket == null ? null : ticket.getId());
            done.put("ticketNo", ticket == null ? null : ticket.getTicketNo());
            done.put("ticketStatus", ticket == null ? null : ticket.getStatus());
            done.put("toolCalls", state.getInvocations());
            done.put("latencyMs", latency);
            done.put("title", session.getTitle());
            if (!citations.isEmpty()) {
                done.put("citations", citations);
            }
            sendEvent(emitter, "done", done, closed);
            emitter.complete();
        } catch (Exception e) {
            log.error("AI 问答处理失败", e);
            if (userMsg != null) {
                try {
                    sessionMapper.refreshStats(userMsg.getSessionId());
                } catch (Exception ignore) {
                    // ignore
                }
            }
            sendEvent(emitter, "error", err("AI 服务处理失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage())), closed);
            try {
                emitter.complete();
            } catch (Exception ignore) {
                // ignore
            }
        }
    }

    /** 用户主动点击「转人工」：生成人工工单并在会话中写入提示消息 */
    public Map<String, Object> transferToHuman(Long sessionId) {
        AuthUser user = UserContext.require();
        AiSession session = sessionMapper.findById(sessionId, user.getTenantId());
        if (session == null) {
            throw new BizException(404, "会话不存在");
        }
        if (!session.getUserId().equals(user.getUserId())) {
            throw new BizException(403, "无权操作该会话");
        }
        List<AiMessage> recent = new ArrayList<>(messageMapper.lastMessages(sessionId, 6));
        Collections.reverse(recent);
        StringBuilder summary = new StringBuilder("用户点击「转人工」。最近对话：\n");
        for (AiMessage m : recent) {
            summary.append("USER".equals(m.getRole()) ? "用户：" : "助手：");
            summary.append(truncate(m.getContent(), 160)).append('\n');
        }
        CreateTicketReq req = new CreateTicketReq();
        req.setTenantId(user.getTenantId());
        req.setUserId(user.getUserId());
        req.setUsername(user.getUsername());
        req.setSessionId(sessionId);
        req.setSource("USER_MANUAL");
        req.setSubject("用户转人工：" + session.getTitle());
        req.setDescription(summary.toString());
        req.setPriority("MEDIUM");
        Result<TicketDTO> res = ticketClient.createTicket(req);
        TicketDTO ticket = res == null ? null : res.getData();
        if (ticket == null) {
            throw new BizException("创建人工工单失败，请稍后重试");
        }

        AiMessage note = new AiMessage();
        note.setSessionId(sessionId);
        note.setTenantId(user.getTenantId());
        note.setUserId(user.getUserId());
        note.setRole("ASSISTANT");
        note.setContent("已为您转接人工客服，工单号：" + ticket.getTicketNo() + "，客服会尽快与您联系。");
        note.setConfidence(1.0);
        note.setNeedHuman(0);
        note.setTicketId(ticket.getId());
        note.setTicketNo(ticket.getTicketNo());
        note.setLatencyMs(0);
        messageMapper.insert(note);
        sessionMapper.refreshStats(sessionId);
        memoryService.append(sessionId, note);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticketId", ticket.getId());
        result.put("ticketNo", ticket.getTicketNo());
        result.put("status", ticket.getStatus());
        result.put("messageId", note.getId());
        result.put("message", note.getContent());
        return result;
    }

    private List<RetrievedChunk> retrieve(Long tenantId, List<Long> kbIds, String query) {
        try {
            RetrieveReq req = new RetrieveReq();
            req.setTenantId(tenantId);
            req.setKbIds(kbIds);
            req.setQuery(query);
            req.setTopK(topK);
            req.setMode("hybrid");
            req.setVectorWeight(vectorWeight);
            req.setMinScore(minScore);
            Result<List<RetrievedChunk>> res = knowledgeClient.retrieve(req);
            return res == null || res.getData() == null ? List.of() : res.getData();
        } catch (Exception e) {
            log.warn("知识库检索失败，本次将不使用 RAG 上下文：{}", e.getMessage());
            return List.of();
        }
    }

    private String buildSystemPrompt(List<Citation> citations) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是 KnowAct 企业智能助手。请严格遵守以下规则：\n")
                .append("1. 优先依据【参考资料】回答用户问题，引用资料时在相应句子末尾标注编号，例如 [1]、[2]。\n")
                .append("2. 如果【参考资料】为空或不足以回答，且没有可用的工具结果，请直接说明“抱歉，我暂时无法从知识库中找到确切答案”，不要编造。\n")
                .append("3. 你可以调用工具：query_order 查订单、query_course_stock 查课程库存、create_ticket 创建人工工单、search_knowledge 检索知识库。涉及订单、库存等实时数据时必须先调用工具，不要猜测。\n")
                .append("4. 当用户明确要求转人工、投诉，或确实无法解决时，请调用 create_ticket 创建工单并告知用户工单号。\n")
                .append("5. 回答使用简体中文，简洁准确，可使用要点列表。\n");
        if (citations.isEmpty()) {
            sb.append("\n【参考资料】\n（无）\n");
        } else {
            sb.append("\n【参考资料】\n");
            for (Citation c : citations) {
                sb.append("[").append(c.getIndex()).append("] 来源：").append(c.getDocName()).append("\n")
                        .append(truncate(c.getContent(), 800)).append("\n\n");
            }
        }
        return sb.toString();
    }

    private TicketDTO autoCreateTicket(AuthUser user, Long sessionId, Long messageId, String question, String answer, double confidence) {
        try {
            CreateTicketReq req = new CreateTicketReq();
            req.setTenantId(user.getTenantId());
            req.setUserId(user.getUserId());
            req.setUsername(user.getUsername());
            req.setSessionId(sessionId);
            req.setMessageId(messageId);
            req.setSource("AI_FALLBACK");
            req.setSubject("AI 低置信转人工：" + truncate(question.replace("\n", " "), 60));
            req.setDescription("用户问题：" + question + "\nAI 回答：" + truncate(answer, 400) + "\n置信度：" + confidence);
            req.setPriority("MEDIUM");
            Result<TicketDTO> res = ticketClient.createTicket(req);
            return res == null ? null : res.getData();
        } catch (Exception e) {
            log.warn("低置信自动创建人工工单失败：{}", e.getMessage());
            return null;
        }
    }

    private void sendEvent(SseEmitter emitter, String name, Object data, AtomicBoolean closed) {
        if (closed.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            closed.set(true);
            log.debug("SSE 发送失败（客户端可能已断开）：{}", e.getMessage());
        }
    }

    private static Map<String, Object> err(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("message", message);
        return m;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
