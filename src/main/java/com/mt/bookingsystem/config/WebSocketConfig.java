package com.mt.bookingsystem.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.*;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        //đăng ký endpoint và thiết lập cơ chế HTTP Long polling dự phòng
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        //đặt destination của các tin nhắn của client đến @MessageMapping(/app/...)
        registry.setApplicationDestinationPrefixes("/app");
        //tạo môi giới tin nhắn để lắng nghe tin nhắn từ server gửi đến kênh bắt đầu bằng /topic
        registry.enableSimpleBroker("/topic");
    }
}
