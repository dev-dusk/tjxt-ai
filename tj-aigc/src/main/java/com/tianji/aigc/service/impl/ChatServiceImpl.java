package com.tianji.aigc.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.tianji.aigc.config.SystemPromptConfig;
import com.tianji.aigc.domain.vo.ChatEventVO;
import com.tianji.aigc.enums.ChatEventTypeEnum;
import com.tianji.aigc.service.ChatService;
import com.tianji.aigc.tools.Constant;
import com.tianji.aigc.tools.ToolResultHolder;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
//@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    @Resource
    @Qualifier("dashScopeChatClient")
    private ChatClient dashScopeChatClient;
    private final SystemPromptConfig systemPromptConfig;
    private static final Map<String, Boolean> GENERATE_STATUS = new ConcurrentHashMap<>();
    private final ChatMemory redisChatMemory;
    private static final ChatEventVO STOP_EVENT = ChatEventVO.builder().eventType(ChatEventTypeEnum.STOP).build();
    private final VectorStore vectorStore;


    @Override
    public Flux<ChatEventVO> chat(String question, String sessionId) {
        // 获取对话id
        var conversationId = ChatService.getConversationId(sessionId);
        StringBuilder outputBuilder = new StringBuilder();
        // 生成请求ID
        var requestId = IdUtil.fastSimpleUUID();

        return dashScopeChatClient.prompt()
                .system(prompt -> prompt.text(systemPromptConfig.getChatSystemMessage().get())
                        .param("now", LocalDateTime.now()))
                .advisors(advisorSpec -> advisorSpec
                        .advisors(new QuestionAnswerAdvisor(vectorStore, SearchRequest.builder().query("").topK(999).build()))
                        .param(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, conversationId))
                .toolContext(MapUtil.<String, Object>builder()
                        .put(Constant.REQUEST_ID, requestId).build())
                .user(question)
                .stream()
                .chatResponse()
                .doFirst(() -> GENERATE_STATUS.put(sessionId, true))
                .doOnComplete(() -> GENERATE_STATUS.remove(sessionId))
                .doOnError(throwable -> GENERATE_STATUS.remove(sessionId))
                .doOnCancel(() -> saveStopHistoryRecord(conversationId, outputBuilder.toString()))
                .takeWhile(s -> Optional.ofNullable(GENERATE_STATUS.get(sessionId)).orElse(false))
                .map(response -> {
                    // 对于响应结果进行处理，如果是最后一条数据，就把此次消息id放到内存中
                    // 主要用于存储消息数据到 redis中，可以根据消息di获取的请求id，再通过请求id就可以获取到参数列表了
                    // 从而解决，在历史聊天记录中没有外参数的问题
                    String finishReason = response.getResult().getMetadata().getFinishReason();
                    if (StrUtil.equals(finishReason, Constant.STOP)) {
                        String messageId = response.getMetadata().getId();
                        ToolResultHolder.put(messageId, Constant.REQUEST_ID, requestId);
                    }
                    // 大模型的输出内容
                    String text = response.getResult().getOutput().getText();
                    outputBuilder.append(text);
                    return ChatEventVO.builder()
                            .eventData(text)
                            .eventType(ChatEventTypeEnum.DATA)
                            .build();
                })
                .concatWith(Flux.defer(() -> {
                    var map = ToolResultHolder.get(requestId);
                    if (CollUtil.isNotEmpty(map)) {
                        ToolResultHolder.remove(requestId);
                        ChatEventVO chatEventVO = ChatEventVO.builder()
                                .eventData(map)
                                .eventType(ChatEventTypeEnum.PARAM)
                                .build();
                        return Flux.just(chatEventVO);
                    }
                    return Flux.just(STOP_EVENT);
                }));
    }

    private void saveStopHistoryRecord(String conversationId, String string) {
        log.info("会话[{}]停止生成，保存历史记录：{}", conversationId, string);
        redisChatMemory.add(conversationId, new AssistantMessage(string));
    }


    /**
     * 停止生成（只能用于输出）
     * @param sessionId
     */
    @Override
    public void stop(String sessionId) {
        GENERATE_STATUS.remove(sessionId);
    }


    


}
