package com.trading.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket / STOMP broker configuration for real-time trade broadcasting.
 *
 * Architecture:
 *  - Clients connect via SockJS to  ws://host/ws-trades
 *  - They subscribe to              /topic/trades
 *  - The server pushes TradeEvent   via SimpMessagingTemplate → /topic/trades
 *  - Clients CAN also send messages /app/**  (reserved for future handlers)
 *
 * The in-process simple broker is used here.  For multi-node deployments
 * this can be replaced by a full-featured broker relay (RabbitMQ / ActiveMQ)
 * using enableStompBrokerRelay() without changing any other code.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * Register the SockJS / STOMP handshake endpoint.
     * SockJS provides a fallback for browsers that do not support native WebSockets.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-trades")   // ws://host:port/ws-trades
                .setAllowedOriginPatterns("*") // restrict in production
                .withSockJS();               // SockJS fallback support
    }

    /**
     * Configure the in-process message broker.
     *
     * /topic   – simple-broker prefix for server → client broadcasts
     * /app     – application-destination prefix for client → server messages
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");      // enables /topic/... destinations
        registry.setApplicationDestinationPrefixes("/app"); // routes /app/... to @MessageMapping
    }
}
