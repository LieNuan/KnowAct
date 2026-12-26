package com.knowact.ai.service;

import com.knowact.ai.entity.AiMessage;
import com.knowact.ai.mapper.AiMessageMapper;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话记忆：t_ai_session / t_ai_message 双表持久化 + Redis 最近 N 条上下文缓存
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionMemoryService {

    private final StringRedisTemplate redisTemplate;
    private final AiMessageMapper messageMapper;

    @Value("${knowact.rag.recent-messages:10}")
    private int recentMessages;
    @Value("${knowact.rag.recent-ttl-hours:24}")
    private long ttlHours;

    private String key(Long sessionId) {
        return "ai:session:" + sessionId + ":recent";
    }

    /** 读取最近 N 条历史消息（优先 Redis，未命中回源数据库并回填缓存） */
    public List<AiMessage> loadRecent(Long sessionId) {
        try {
            List<String> cached = redisTemplate.opsForList().range(key(sessionId), 0, -1);
            if (cached != null && !cached.isEmpty()) {
                List<AiMessage> list = new ArrayList<>(cached.size());
                for (String json : cached) {
                    AiMessage m = JsonUtil.parse(json, AiMessage.class);
                    if (m != null && m.getContent() != null) {
                        list.add(m);
                    }
                }
                if (!list.isEmpty()) {
                    return list;
                }
            }
        } catch (Exception e) {
            log.warn("读取 Redis 会话缓存失败，将回源数据库：{}", e.getMessage());
        }
        List<AiMessage> db = new ArrayList<>(messageMapper.lastMessages(sessionId, recentMessages));
        Collections.reverse(db);
        if (!db.isEmpty()) {
            try {
                redisTemplate.delete(key(sessionId));
                for (AiMessage m : db) {
                    redisTemplate.opsForList().rightPush(key(sessionId), JsonUtil.toJson(m));
                }
                redisTemplate.opsForList().trim(key(sessionId), -recentMessages, -1);
                redisTemplate.expire(key(sessionId), Duration.ofHours(ttlHours));
            } catch (Exception e) {
                log.warn("回填 Redis 会话缓存失败：{}", e.getMessage());
            }
        }
        return db;
    }

    /** 追加消息到最近上下文缓存并截取最近 N 条 */
    public void append(Long sessionId, AiMessage... messages) {
        try {
            for (AiMessage m : messages) {
                if (m == null || m.getContent() == null) {
                    continue;
                }
                redisTemplate.opsForList().rightPush(key(sessionId), JsonUtil.toJson(m));
            }
            redisTemplate.opsForList().trim(key(sessionId), -recentMessages, -1);
            redisTemplate.expire(key(sessionId), Duration.ofHours(ttlHours));
        } catch (Exception e) {
            log.warn("写入 Redis 会话缓存失败：{}", e.getMessage());
        }
    }

    public void evict(Long sessionId) {
        try {
            redisTemplate.delete(key(sessionId));
        } catch (Exception e) {
            log.warn("清理 Redis 会话缓存失败：{}", e.getMessage());
        }
    }
}
