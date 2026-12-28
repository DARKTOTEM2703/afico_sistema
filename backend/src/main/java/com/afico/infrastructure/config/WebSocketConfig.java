package com.afico.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket Configuration for Real-Time Communication
 * 
 * CURRENT: SimpleBroker (in-memory, single server)
 * PRODUCTION: Redis PubSub (multi-server, horizontal scaling)
 * 
 * SimpleBroker Limitations:
 * - Messages only broadcast within single JVM instance
 * - No support for horizontal scaling
 * - Max ~10k concurrent connections
 * 
 * Redis PubSub Benefits:
 * - Shared message broker across multiple backend instances
 * - Horizontal scaling support
 * - Session persistence
 * - Load balancer compatible
 */
/** Apagado por defecto: el rastreo usa REST y el navegador no puede enviar el JWT al abrir un WebSocket. */
@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.websocket.enabled", havingValue = "true")
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${spring.web.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // En memoria: suficiente con una sola instancia (Redis no habla STOMP, no sirve como broker)
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // WebSocket endpoint with SockJS fallback
        registry.addEndpoint("/ws-gps")
                .setAllowedOrigins(allowedOrigins)
                .withSockJS();
        
        // Native WebSocket endpoint (no SockJS)
        registry.addEndpoint("/ws-gps")
                .setAllowedOrigins(allowedOrigins);
    }
}

