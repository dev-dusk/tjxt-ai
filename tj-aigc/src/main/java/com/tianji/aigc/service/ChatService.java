package com.tianji.aigc.service;

import com.tianji.aigc.domain.vo.ChatEventVO;
import com.tianji.common.utils.UserContext;
import reactor.core.publisher.Flux;

public interface ChatService {

    static String getConversationId(String sessionId) {
        return UserContext.getUser() + "_" + sessionId;
    }

    Flux<ChatEventVO> chat(String question, String sessionId);

    void stop(String sessionId);

    default String chatText(String question) {
        return "未实现";
    }

}
