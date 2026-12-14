package com.evgrid.session.ocpp;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class OcppWebSocketConfig implements WebSocketConfigurer {

    private final OcppWebSocketHandler ocppHandler;

    public OcppWebSocketConfig(OcppWebSocketHandler ocppHandler) {
        this.ocppHandler = ocppHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(ocppHandler, "/ocpp", "/ocpp/{chargePointCode}")
                .setAllowedOriginPatterns("*");
    }
}
