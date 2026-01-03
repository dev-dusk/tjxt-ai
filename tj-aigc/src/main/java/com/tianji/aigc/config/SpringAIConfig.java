package com.tianji.aigc.config;

import com.tianji.aigc.tools.CourseTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SpringAIConfig {


    /**
     * 配置ChatClient工具
     * @param dashScopeChatClientBuilder
     * @return
     */
    @Bean
    public ChatClient dashScopeChatClient(@Qualifier("dashScopeChatClientBuilder") ChatClient.Builder dashScopeChatClientBuilder,
                                          Advisor loggerAdvisor,
                                          Advisor messageChatMemoryAdvisor,
                                          CourseTools courseTools,
                                          Advisor recordOptimizationAdvisor) {
        return dashScopeChatClientBuilder
                .defaultAdvisors(loggerAdvisor, messageChatMemoryAdvisor, recordOptimizationAdvisor)
//                .defaultTools(courseTools)
                .build();
    }


    @Bean
    public ChatClient openAiChatClient(@Qualifier("openAiChatClientBuilder") ChatClient.Builder openAiChatClientBuilder,
                                       Advisor loggerAdvisor  // 日志记录器
    ) {
        return openAiChatClientBuilder
                .defaultAdvisors(loggerAdvisor)
                .build();
    }


    /**
     * 配置日志记录器
     */
    @Bean
    public Advisor loggerAdvisor() {
        return new SimpleLoggerAdvisor();
    }


    @Bean
    public ChatMemory chatMemory() {
        return new RedisChatMemory();
    }

    /**
     * 基于redis的会话记忆
     */
    @Bean
    public Advisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        return new MessageChatMemoryAdvisor(chatMemory);
    }



}
