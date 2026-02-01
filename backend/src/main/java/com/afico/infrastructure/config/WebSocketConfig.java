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
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${app.websocket.broker.type:simple}")
    private String brokerType;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        if ("redis".equalsIgnoreCase(brokerType)) {
            // PRODUCTION: Redis PubSub for horizontal scaling
            config.enableStompBrokerRelay("/topic", "/queue")
                .setRelayHost(redisHost)
                .setRelayPort(redisPort)
                .setClientLogin("guest")  // Configure in application.properties
                .setClientPasscode("guest")
                .setSystemLogin("guest")
                .setSystemPasscode("guest")
                .setVirtualHost("/");
            
            config.setApplicationDestinationPrefixes("/app");
            config.setUserDestinationPrefix("/user");
        } else {
            // DEVELOPMENT: SimpleBroker (in-memory, single server)
            config.enableSimpleBroker("/topic", "/queue");
            config.setApplicationDestinationPrefixes("/app");
        }
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // WebSocket endpoint with SockJS fallback
        registry.addEndpoint("/ws-gps")
                .setAllowedOrigins(
                    "http://localhost:3000", 
                    "http://localhost:3001", 
                    "http://localhost:3002", 
                    "http://localhost:3003"
                )
                .withSockJS();
        
        // Native WebSocket endpoint (no SockJS)
        registry.addEndpoint("/ws-gps")
                .setAllowedOrigins(
                    "http://localhost:3000", 
                    "http://localhost:3001", 
                    "http://localhost:3002", 
                    "http://localhost:3003"
                );
    }
}

