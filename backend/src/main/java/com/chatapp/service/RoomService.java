package com.chatapp.service;

import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.RoomMemberResponse;
import com.chatapp.dto.RoomResponse;
import com.chatapp.entity.ChatRoom;
import com.chatapp.entity.Message;
import com.chatapp.entity.RoomMember;
import com.chatapp.entity.RoomRole;
import com.chatapp.entity.RoomType;
import com.chatapp.entity.User;
import com.chatapp.exception.BadRequestException;
import com.chatapp.exception.DuplicateResourceException;
import com.chatapp.exception.ResourceNotFoundException;
import com.chatapp.repository.ChatRoomRepository;
import com.chatapp.repository.MessageRepository;
import com.chatapp.repository.RoomMemberRepository;
import com.chatapp.repository.UserRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages 1-to-1 and group chat rooms, strict membership checks, and unread message counts.
 */
@Service
public class RoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final PresenceService presenceService;

    public RoomService(
        ChatRoomRepository chatRoomRepository,
        RoomMemberRepository roomMemberRepository,
        UserRepository userRepository,
        MessageRepository messageRepository,
        PresenceService presenceService
    ) {
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.presenceService = presenceService;
    }

    @Transactional
    public RoomResponse createOrGetDirectRoom(Long currentUserId, Long targetUserId) {
        if (currentUserId.equals(targetUserId)) {
            throw new BadRequestException("Cannot create a direct chat with yourself");
        }
        User currentUser = findUserOrThrow(currentUserId);
        User targetUser = findUserOrThrow(targetUserId);

        long minId = Math.min(currentUserId, targetUserId);
        long maxId = Math.max(currentUserId, targetUserId);
        String directKey = "DM:" + minId + ":" + maxId;

        Optional<ChatRoom> existing = chatRoomRepository.findByDirectKey(directKey);
        if (existing.isPresent()) {
            RoomMember member = assertMember(existing.get().getId(), currentUserId);
            return toRoomResponse(existing.get(), member, currentUserId, presenceService.getOnlineUserIds());
        }

        try {
            ChatRoom room = chatRoomRepository.save(new ChatRoom(null, RoomType.DIRECT, directKey, currentUser));
            RoomMember currentMember = roomMemberRepository.save(new RoomMember(room, currentUser, RoomRole.MEMBER));
            roomMemberRepository.save(new RoomMember(room, targetUser, RoomRole.MEMBER));
            return toRoomResponse(room, currentMember, currentUserId, presenceService.getOnlineUserIds());
        } catch (DataIntegrityViolationException ex) {
            // Concurrent creation hit unique direct_key; fetch the winner row cleanly.
            ChatRoom winner = chatRoomRepository.findByDirectKey(directKey)
                .orElseThrow(() -> ex);
            RoomMember member = assertMember(winner.getId(), currentUserId);
            return toRoomResponse(winner, member, currentUserId, presenceService.getOnlineUserIds());
        }
    }

    @Transactional
    public RoomResponse createGroupRoom(Long creatorId, String name, List<Long> memberIds) {
        User creator = findUserOrThrow(creatorId);
        ChatRoom room = chatRoomRepository.save(new ChatRoom(name.trim(), RoomType.GROUP, null, creator));

        RoomMember creatorMembership = roomMemberRepository.save(new RoomMember(room, creator, RoomRole.ADMIN));
        Set<Long> uniqueIds = new LinkedHashSet<>(memberIds);
        uniqueIds.remove(creatorId);
        for (Long memberId : uniqueIds) {
            User memberUser = findUserOrThrow(memberId);
            roomMemberRepository.save(new RoomMember(room, memberUser, RoomRole.MEMBER));
        }

        return toRoomResponse(room, creatorMembership, creatorId, presenceService.getOnlineUserIds());
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> getUserRooms(Long currentUserId) {
        Set<Long> onlineIds = presenceService.getOnlineUserIds();
        List<RoomMember> memberships = roomMemberRepository.findAllByUserIdWithRoom(currentUserId);

        return memberships.stream()
            .map(m -> toRoomResponse(m.getRoom(), m, currentUserId, onlineIds))
            .sorted(Comparator.comparing(
                (RoomResponse r) -> r.lastMessage() != null ? r.lastMessage().createdAt() : r.createdAt(),
                Comparator.reverseOrder()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public RoomResponse getRoomById(Long roomId, Long currentUserId) {
        RoomMember member = assertMember(roomId, currentUserId);
        return toRoomResponse(member.getRoom(), member, currentUserId, presenceService.getOnlineUserIds());
    }

    @Transactional
    public RoomResponse addMemberToGroup(Long roomId, Long requesterId, Long targetUserId) {
        RoomMember requester = assertMember(roomId, requesterId);
        ChatRoom room = requester.getRoom();
        if (room.getType() != RoomType.GROUP) {
            throw new BadRequestException("Cannot add members to a direct 1-to-1 room");
        }
        if (roomMemberRepository.existsByRoomIdAndUserId(roomId, targetUserId)) {
            throw new DuplicateResourceException("User is already a member of this room");
        }
        User target = findUserOrThrow(targetUserId);
        roomMemberRepository.save(new RoomMember(room, target, RoomRole.MEMBER));
        return toRoomResponse(room, requester, requesterId, presenceService.getOnlineUserIds());
    }

    @Transactional
    public void markRoomAsRead(Long roomId, Long userId) {
        RoomMember member = assertMember(roomId, userId);
        member.setLastReadAt(Instant.now());
        roomMemberRepository.save(member);
    }

    public RoomMember assertMember(Long roomId, Long userId) {
        if (!chatRoomRepository.existsById(roomId)) {
            throw new ResourceNotFoundException("Chat room not found");
        }
        return roomMemberRepository.findByRoomIdAndUserId(roomId, userId)
            .orElseThrow(() -> new AccessDeniedException("You are not a member of this chat room"));
    }

    private User findUserOrThrow(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private RoomResponse toRoomResponse(ChatRoom room, RoomMember currentMember, Long currentUserId, Set<Long> onlineIds) {
        List<RoomMemberResponse> members = roomMemberRepository.findAllByRoomIdWithUser(room.getId()).stream()
            .map(rm -> new RoomMemberResponse(
                rm.getUser().getId(),
                rm.getUser().getUsername(),
                rm.getUser().getDisplayName(),
                rm.getRole(),
                onlineIds.contains(rm.getUser().getId())
            ))
            .toList();

        String resolvedName = room.getName();
        if (room.getType() == RoomType.DIRECT) {
            resolvedName = members.stream()
                .filter(m -> !m.userId().equals(currentUserId))
                .map(RoomMemberResponse::displayName)
                .findFirst()
                .orElse("Direct Chat");
        }

        MessageResponse lastMsg = messageRepository.findTopByRoomIdOrderByCreatedAtDesc(room.getId())
            .map(MessageService::toMessageResponse)
            .orElse(null);

        long unreadCount = messageRepository.countByRoomIdAndCreatedAtAfterAndSenderIdNot(
            room.getId(),
            currentMember.getLastReadAt(),
            currentUserId
        );

        return new RoomResponse(
            room.getId(),
            resolvedName,
            room.getType(),
            room.getCreatedAt(),
            unreadCount,
            lastMsg,
            members
        );
    }
}
