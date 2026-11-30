package com.chatapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request to create a new group chat room.
 */
public record CreateGroupRoomRequest(
    @NotBlank(message = "Group name is required")
    @Size(min = 2, max = 80, message = "Group name must be between 2 and 80 characters")
    String name,

    @NotEmpty(message = "Select at least one member for the group")
    List<Long> memberIds
) {}
