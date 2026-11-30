package com.chatapp.service;

import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.PageResponse;
import com.chatapp.dto.SendMessageRequest;
import com.chatapp.entity.ChatRoom;
import com.chatapp.entity.Message;
import com.chatapp.entity.RoomMember;
import com.chatapp.entity.User;
import com.chatapp.exception.ResourceNotFoundException;
import com.chatapp.repository.MessageRepository;
import com.chatapp.repository.UserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists and retrieves chat messages with room-membership authorization and duplicate-send protection.
 */
@Service
public class MessageService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final RoomService roomService;

    public MessageService(
        MessageRepository messageRepository,
        UserRepository userRepository,
        RoomService roomService
    ) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.roomService = roomService;
    }

    @Transactional
    public MessageResponse sendMessage(Long senderId, SendMessageRequest request) {
        RoomMember membership = roomService.assertMember(request.roomId(), senderId);
        ChatRoom room = membership.getRoom();
        User sender = userRepository.findById(senderId)
            .orElseThrow(() -> new ResourceNotFoundException("Sender not found"));

        String clientMessageId = normalizeClientId(request.clientMessageId());
        if (clientMessageId != null) {
            Optional<Message> existing = messageRepository.findBySenderIdAndClientMessageId(senderId, clientMessageId);
            if (existing.isPresent()) {
                return toMessageResponse(existing.get());
            }
        }

        Message message = new Message(room, sender, request.content().trim(), clientMessageId);
        try {
            Message saved = messageRepository.save(message);
            return toMessageResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            // Protect against concurrent duplicate WebSocket retries carrying the same clientMessageId.
            if (clientMessageId != null) {
                Optional<Message> existing = messageRepository.findBySenderIdAndClientMessageId(senderId, clientMessageId);
                if (existing.isPresent()) {
                    return toMessageResponse(existing.get());
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> getRoomMessages(Long roomId, Long userId, int page, int size) {
        roomService.assertMember(roomId, userId);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);
        Page<MessageResponse> mapped = messageRepository
            .findByRoomIdOrderByCreatedAtDesc(roomId, pageable)
            .map(MessageService::toMessageResponse);
        return PageResponse.from(mapped);
    }

    public static MessageResponse toMessageResponse(Message m) {
        return new MessageResponse(
            m.getId(),
            m.getRoom().getId(),
            m.getSender().getId(),
            m.getSender().getUsername(),
            m.getSender().getDisplayName(),
            m.getContent(),
            m.getClientMessageId(),
            m.getCreatedAt()
        );
    }

    private String normalizeClientId(String clientMessageId) {
        if (clientMessageId == null || clientMessageId.isBlank()) {
            return null;
        }
        return clientMessageId.trim();
    }
}
