package com.chatapp.websocket;

import com.chatapp.dto.PresenceEvent;
import com.chatapp.security.UserPrincipal;
import com.chatapp.service.PresenceService;
import java.security.Principal;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Updates Redis online presence when a WebSocket STOMP session connects or disconnects and broadcasts the change.
 */
@Component
public class WebSocketPresenceListener {

    private final PresenceService presenceService;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketPresenceListener(
        PresenceService presenceService,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.presenceService = presenceService;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        UserPrincipal principal = resolvePrincipal(StompHeaderAccessor.wrap(event.getMessage()).getUser());
        if (principal == null) {
            return;
        }
        presenceService.markOnline(principal.getId());
        messagingTemplate.convertAndSend(
            "/topic/presence",
            new PresenceEvent(principal.getId(), principal.getUsername(), true)
        );
    }

    @EventListener
    public void handleSessionDisconnected(SessionDisconnectEvent event) {
        UserPrincipal principal = resolvePrincipal(StompHeaderAccessor.wrap(event.getMessage()).getUser());
        if (principal == null) {
            return;
        }
        presenceService.markOffline(principal.getId());
        messagingTemplate.convertAndSend(
            "/topic/presence",
            new PresenceEvent(principal.getId(), principal.getUsername(), false)
        );
    }

    private UserPrincipal resolvePrincipal(Principal user) {
        if (user instanceof UsernamePasswordAuthenticationToken auth
            && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}
