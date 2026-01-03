package com.tianji.aigc.agent;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.tianji.aigc.domain.vo.ChatEventVO;
import com.tianji.aigc.enums.ChatEventTypeEnum;
import com.tianji.aigc.service.Agent;
import com.tianji.aigc.service.ChatService;
import com.tianji.aigc.service.ChatSessionService;
import com.tianji.aigc.tools.Constant;
import com.tianji.aigc.tools.ToolResultHolder;
import com.tianji.common.utils.UserContext;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import reactor.core.publisher.Flux;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public abstract class AbstractAgent implements Agent {

    @Resource
    private ChatSessionService chatSessionService;
    @Resource
    @Qualifier("dashScopeChatClient")
    private ChatClient dashScopeChatClient;
    @Resource
    private ChatMemory chatMemory;

    // 输出结束的标记
    public static final ChatEventVO STOP_EVENT = ChatEventVO.builder().eventType(ChatEventTypeEnum.STOP).build();

    // 存储大模型的生成状态，这里采用ConcurrentHashMap是确保线程安全
    // 目前的版本暂时用Map实现，如果考虑分布式环境的话，可以考虑用redis来实现
    public static final Map<String, Boolean> GENERATE_STATUS = new ConcurrentHashMap<>();


    /**
     * 处理标准请求（非流式）
     *
     * @param question  用户输入的问题
     * @param sessionId 会话唯一标识
     * @return 最终处理结果字符串
     */
    @Override
    public String process(String question, String sessionId) {
        return getChatClientRequest(sessionId, generateRequestId(), question)
                .call().content();
    }


    /**
     * 处理流式请求（如流式回答）
     *
     * @param question  用户输入的问题
     * @param sessionId 会话唯一标识
     * @return 包含中间结果的反应式事件流（Flux）
     */
    @Override
    public Flux<ChatEventVO> processStream(String question, String sessionId) {
        Long userId = UserContext.getUser();
        String requestId = generateRequestId();
        StringBuilder outputBuilder = new StringBuilder();
        GENERATE_STATUS.put(sessionId, true);
        return getChatClientRequest(sessionId, requestId, question)
                .stream()
                .chatResponse()
                .doFirst(() -> GENERATE_STATUS.put(sessionId, true))
                .doOnComplete(() -> GENERATE_STATUS.remove(sessionId))
                .doOnError(throwable -> GENERATE_STATUS.remove(sessionId))
                .doOnCancel(() -> //输出被取消时，保存输出的内容到历史记录中
                        saveStopHistoryRecord(sessionId, outputBuilder.toString()))
                .takeWhile(s -> Optional.ofNullable(GENERATE_STATUS.get(sessionId)).orElse(false))
                .map(chatResponse -> {
                    String finishReason = chatResponse.getResult().getMetadata().getFinishReason();
                    if (StrUtil.equals(finishReason, Constant.STOP)) {
                        String messageId = chatResponse.getMetadata().getId();
                        ToolResultHolder.put(messageId, Constant.REQUEST_ID, requestId);
                    }
                    String text = chatResponse.getResult().getOutput().getText();
                    outputBuilder.append(text);
                    return ChatEventVO.builder()
                            .eventData(text)
                            .eventType(ChatEventTypeEnum.DATA)
                            .build();
                })
                .concatWith(Flux.defer(() -> {
                    Map<String, Object> map = ToolResultHolder.get(requestId);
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

    private void saveStopHistoryRecord(String sessionId, String string) {
        String conversationId = ChatService.getConversationId(sessionId);
        log.info("会话[{}]停止生成，保存历史记录：{}", conversationId, string);
        chatMemory.add(conversationId, new AssistantMessage(string));
    }


    private ChatClient.ChatClientRequestSpec getChatClientRequest(String sessionId, String requestId, String question) {
        return dashScopeChatClient.prompt()
                .system(promptSystemSpec -> promptSystemSpec.text(systemMessage()).params(systemMessageParams()))
                .advisors(advisorSpec -> advisorSpec.advisors(advisors()).params(advisorParams(sessionId, requestId)))
                .tools(tools())
                .toolContext(toolContext(sessionId, requestId))
                .user(question);
    }


    private String generateRequestId() {
        return IdUtil.fastSimpleUUID();
    }


    @Override
    public Map<String, Object> advisorParams(String sessionId, String requestId) {
        String conversationId = ChatService.getConversationId(sessionId);
        return Map.of(AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY, conversationId);
    }

    @Override
    public void stop(String sessionId) {
        GENERATE_STATUS.remove(sessionId);
    }


}
