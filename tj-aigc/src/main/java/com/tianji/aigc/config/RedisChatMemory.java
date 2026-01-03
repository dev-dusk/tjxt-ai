package com.tianji.aigc.config;

import cn.hutool.core.collection.CollStreamUtil;
import cn.hutool.core.collection.CollUtil;
import com.tianji.aigc.utils.MessageUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.data.redis.core.BoundListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
@Slf4j
@Component
public class RedisChatMemory implements ChatMemory {

    private static final String PREFIX = "chat:";
    private final String prefix;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public RedisChatMemory() {
        this.prefix = PREFIX;
    }

    public RedisChatMemory(String prefix) {
        this.prefix = prefix;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        if (CollUtil.isEmpty(messages)) {
            return;
        }
        String key = getKey(conversationId);
        BoundListOperations<String, String> boundListOps = stringRedisTemplate.boundListOps(key);
        messages.forEach( message -> boundListOps.rightPush(MessageUtil.toJson( message)));
    }

    /**
     * 根据会话ID获取指定数量的最新消息
     *
     * @param conversationId 会话唯一标识符
     * @param lastN          需要获取的最后N条消息数量（N>0）
     * @return 包含消息对象的列表，若lastN<=0则返回空列表
     */
    @Override
    public List<Message> get(String conversationId, int lastN) {
        if (lastN <= 0) {
            return List.of();
        }
        BoundListOperations<String, String> boundListOps = stringRedisTemplate.boundListOps(getKey(conversationId));
        List<String> rightPop = boundListOps.rightPop(lastN);
        log.info("获取最新{}条消息：{}", lastN, rightPop);
        return CollStreamUtil.toList(rightPop, MessageUtil::toMessage);
    }

    @Override
    public void clear(String conversationId) {
        String key = getKey(conversationId);
        stringRedisTemplate.delete(key);
    }

    private String getKey(String conversationId) {
        return prefix + conversationId;
    }

    public void optimization(String conversationId) {
        var redisKey = this.getKey(conversationId);
        var listOps = this.stringRedisTemplate.boundListOps(redisKey);
        // 从Redis列表右侧弹出2个元素
        listOps.rightPop(2);
    }


}
