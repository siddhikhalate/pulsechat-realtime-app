package com.chatapp.websocket;

import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.SendMessageRequest;
import com.chatapp.dto.TypingEvent;
import com.chatapp.dto.TypingRequest;
import com.chatapp.security.UserPrincipal;
import com.chatapp.service.MessageService;
import com.chatapp.service.PresenceService;
import com.chatapp.service.RoomService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

/**
 * Handles incoming STOMP messages for chat delivery, typing indicators, and presence heartbeats.
 */
@Controller
public class ChatWebSocketController {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketController.class);

    private final MessageService messageService;
    private final RoomService roomService;
    private final PresenceService presenceService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(
        MessageService messageService,
        RoomService roomService,
        PresenceService presenceService,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.messageService = messageService;
        this.roomService = roomService;
        this.presenceService = presenceService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Valid @Payload SendMessageRequest request, Principal principal) {
        UserPrincipal sender = StompAuthChannelInterceptor.extractPrincipal(principal);
        MessageResponse saved = messageService.sendMessage(sender.getId(), request);
        messagingTemplate.convertAndSend("/topic/rooms." + request.roomId(), saved);
    }

    @MessageMapping("/chat.typing")
    public void sendTyping(@Valid @Payload TypingRequest request, Principal principal) {
        UserPrincipal sender = StompAuthChannelInterceptor.extractPrincipal(principal);
        roomService.assertMember(request.roomId(), sender.getId());
        TypingEvent event = new TypingEvent(
            request.roomId(),
            sender.getId(),
            sender.getUsername(),
            sender.getDisplayName(),
            request.typing()
        );
        messagingTemplate.convertAndSend("/topic/rooms." + request.roomId() + ".typing", event);
    }

    @MessageMapping("/presence.ping")
    public void heartbeat(Principal principal) {
        UserPrincipal user = StompAuthChannelInterceptor.extractPrincipal(principal);
        presenceService.markOnline(user.getId());
    }

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public Map<String, String> handleError(Exception ex) {
        log.warn("WebSocket error: {}", ex.getMessage());
        return Map.of("error", ex.getMessage() != null ? ex.getMessage() : "WebSocket request failed");
    }
}
