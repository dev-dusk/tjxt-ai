package com.tianji.aigc.agent;

import cn.hutool.core.map.MapUtil;
import com.tianji.aigc.config.SystemPromptConfig;
import com.tianji.aigc.enums.AgentTypeEnum;
import com.tianji.aigc.tools.Constant;
import com.tianji.aigc.tools.CourseTools;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 课程推荐智能体
 */
@Component
@RequiredArgsConstructor
public class RecommendAgent extends AbstractAgent{

    private final SystemPromptConfig systemPromptConfig;
    private final VectorStore vectorStore;
    private final CourseTools courseTools;

    @Override
    public AgentTypeEnum getAgentType() {
        return AgentTypeEnum.RECOMMEND;
    }

    @Override
    public String systemMessage() {
        return systemPromptConfig.getRecommendAgentSystemMessage().get();
    }


    @Override
    public List<Advisor> advisors() {
        SearchRequest searchRequest = SearchRequest.builder().query("").topK(999).build();
        return List.of(new QuestionAnswerAdvisor(vectorStore, searchRequest));
    }


    @Override
    public Object[] tools() {
        return new Object[]{courseTools};
    }


    @Override
    public Map<String, Object> toolContext(String sessionId, String requestId) {
        return MapUtil.<String, Object>builder()
                .put(Constant.REQUEST_ID, requestId)
                .build();
    }
}
