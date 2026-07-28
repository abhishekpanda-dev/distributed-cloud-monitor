package com.monitoringplatform.server.realtime;

import com.monitoringplatform.server.auth.InvalidJwtException;
import com.monitoringplatform.server.auth.JwtService;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.util.StringUtils;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    public static final String ENDPOINT = "/ws";
    private final JwtService jwtService;

    public WebSocketConfig(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(ENDPOINT).setAllowedOriginPatterns("*");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor =
                        org.springframework.messaging.support.MessageHeaderAccessor.getAccessor(
                                message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }
                if (accessor.getCommand() == StompCommand.CONNECT) {
                    String authorization =
                            accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
                    if (!StringUtils.hasText(authorization)
                            || !authorization.startsWith("Bearer ")) {
                        throw new InvalidJwtException(
                                "WebSocket authentication is required");
                    }
                    String username = jwtService.validateAndGetSubject(
                            authorization.substring("Bearer ".length()));
                    accessor.setUser(UsernamePasswordAuthenticationToken.authenticated(
                            username, null,
                            java.util.List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
                } else if (accessor.getCommand() == StompCommand.SUBSCRIBE
                        && accessor.getUser() == null) {
                    throw new InvalidJwtException(
                            "WebSocket authentication is required");
                }
                return message;
            }
        });
    }
}
