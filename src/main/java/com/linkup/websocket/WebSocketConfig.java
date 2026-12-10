package com.linkup.websocket;

import java.util.Map;

import com.linkup.auth.AuthController;

import jakarta.servlet.http.HttpSession;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatHandler chatHandler;

    public WebSocketConfig(ChatHandler chatHandler) {
        this.chatHandler = chatHandler;
    }

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        registry.addHandler(chatHandler, "/ws")
                .addInterceptors(new HandshakeInterceptor() {

            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes) {

                if (request instanceof ServletServerHttpRequest servletRequest) {

                    HttpSession session = servletRequest
                            .getServletRequest()
                            .getSession(false);

                    if (session != null) {

                        Object userId = session.getAttribute(
                                AuthController.SESSION_USER_ID);

                        if (userId != null) {

                            attributes.put(
                                    AuthController.SESSION_USER_ID,
                                    String.valueOf(userId));

                            attributes.put(
                                    "httpSessionId",
                                    session.getId());

                            return true;
                        }
                    }
                }

                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            @Override
            public void afterHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Exception exception) {
                // No additional action required
            }
        });
    }
}
