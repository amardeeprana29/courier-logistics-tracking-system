package com.courier.logistics.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(
        name = "courier.ai.enabled",
        havingValue = "true"
)
public class AiConfig {

    @Bean
    public ChatClient logisticsChatClient(ChatClient.Builder builder) {

        return builder.build();
    }
}