package com.chatapp.dto;

import com.chatapp.entity.RoomRole;

/**
 * Member summary inside a chat room.
 */
public record RoomMemberResponse(
    Long userId,
    String username,
    String displayName,
    RoomRole role,
    boolean online
) {}
