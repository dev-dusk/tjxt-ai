package com.tianji.aigc.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.exception.NacosException;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Getter
@Configuration
@RequiredArgsConstructor
public class SystemPromptConfig {

    private final NacosConfigManager nacosConfigManager;
    private final AIProperties aiProperties;
    private final AtomicReference<String> chatSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> routeAgentSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> recommendAgentSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> buyAgentSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> consultAgentSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> knowledgeAgentSystemMessage = new AtomicReference<>();
    private final AtomicReference<String> textSystemMessage = new AtomicReference<>();

    @PostConstruct
    public void init() throws NacosException {
        loadConfig(chatSystemMessage, aiProperties.getSystem().getChat().getDataId());
        loadConfig(routeAgentSystemMessage, aiProperties.getSystem().getRouteAgent().getDataId());
        loadConfig(recommendAgentSystemMessage, aiProperties.getSystem().getRecommendAgent().getDataId());
        loadConfig(buyAgentSystemMessage, aiProperties.getSystem().getBuyAgent().getDataId());
        loadConfig(consultAgentSystemMessage, aiProperties.getSystem().getConsultAgent().getDataId());
        loadConfig(knowledgeAgentSystemMessage, aiProperties.getSystem().getKnowledgeAgent().getDataId());
        loadConfig(textSystemMessage, aiProperties.getSystem().getText().getDataId());
    }

    private void loadConfig(AtomicReference<String> message, String dataId) throws NacosException {
        String group = aiProperties.getSystem().getChat().getGroup();
        String config = nacosConfigManager.getConfigService().getConfig(
                dataId,
                group,
                aiProperties.getSystem().getChat().getTimeoutMs());
        message.set(config);
        log.info("读取{}成功", message);
        nacosConfigManager.getConfigService().addListener(dataId, group, new Listener() {
            @Override
            public Executor getExecutor() {
                return null;
            }

            @Override
            public void receiveConfigInfo(String s) {
                message.set(s);
                log.info("更新{}成功", message);
            }
        });
    }


}
