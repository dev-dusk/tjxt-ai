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

    @PostConstruct
    public void init() throws NacosException {
        String dataId = aiProperties.getSystem().getChat().getDataId();
        String group = aiProperties.getSystem().getChat().getGroup();
        String config = nacosConfigManager.getConfigService().getConfig(
                dataId,
                group,
                aiProperties.getSystem().getChat().getTimeoutMs());
        chatSystemMessage.set(config);
        log.info("读取{}成功，内容为：{}", chatSystemMessage, config);
        nacosConfigManager.getConfigService().addListener(dataId, group, new Listener() {
            @Override
            public Executor getExecutor() {
                return null;
            }

            @Override
            public void receiveConfigInfo(String s) {
                chatSystemMessage.set(s);
                log.info("更新{}成功，内容为：{}", chatSystemMessage, s);
            }
        });
    }




}
