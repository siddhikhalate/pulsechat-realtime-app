package com.chatapp.dto;

import com.chatapp.entity.RoomType;
import java.time.Instant;
import java.util.List;

/**
 * Summary and member list of a 1-to-1 or group chat room for the authenticated user.
 */
public record RoomResponse(
    Long id,
    String name,
    RoomType type,
    Instant createdAt,
    long unreadCount,
    MessageResponse lastMessage,
    List<RoomMemberResponse> members
) {}
