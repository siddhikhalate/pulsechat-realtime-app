package com.chatapp.websocket;

import com.chatapp.repository.RoomMemberRepository;
import com.chatapp.security.CustomUserDetailsService;
import com.chatapp.security.JwtService;
import com.chatapp.security.UserPrincipal;
import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/**
 * Enforces JWT authentication on STOMP CONNECT and room-membership authorization on SUBSCRIBE.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Pattern ROOM_TOPIC_PATTERN = Pattern.compile("^/topic/rooms\\.(\\d+)(?:\\.typing)?$");

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final RoomMemberRepository roomMemberRepository;

    public StompAuthChannelInterceptor(
        JwtService jwtService,
        CustomUserDetailsService userDetailsService,
        RoomMemberRepository roomMemberRepository
    ) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.roomMemberRepository = roomMemberRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            authenticateConnection(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authorizeSubscription(accessor);
        }

        return message;
    }

    private void authenticateConnection(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            throw new MessagingException("Missing or invalid Authorization header on STOMP CONNECT");
        }
        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        try {
            String username = jwtService.extractUsername(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);
            if (!jwtService.isTokenValid(token, userDetails)) {
                throw new MessagingException("Expired or invalid JWT token");
            }
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
            );
            accessor.setUser(auth);
        } catch (MessagingException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new MessagingException("WebSocket authentication failed", ex);
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null) {
            return;
        }
        Matcher matcher = ROOM_TOPIC_PATTERN.matcher(destination);
        if (!matcher.matches()) {
            return;
        }
        UserPrincipal principal = extractPrincipal(accessor.getUser());
        Long roomId = Long.parseLong(matcher.group(1));
        if (!roomMemberRepository.existsByRoomIdAndUserId(roomId, principal.getId())) {
            throw new AccessDeniedException("Not authorized to subscribe to room " + roomId);
        }
    }

    public static UserPrincipal extractPrincipal(Principal user) {
        if (user instanceof UsernamePasswordAuthenticationToken auth
            && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        throw new AccessDeniedException("Unauthenticated WebSocket session");
    }
}
