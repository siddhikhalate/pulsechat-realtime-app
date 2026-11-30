package com.chatapp.controller;

import com.chatapp.dto.AddMemberRequest;
import com.chatapp.dto.CreateDirectRoomRequest;
import com.chatapp.dto.CreateGroupRoomRequest;
import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.PageResponse;
import com.chatapp.dto.RoomResponse;
import com.chatapp.security.UserPrincipal;
import com.chatapp.service.MessageService;
import com.chatapp.service.RoomService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for 1-to-1 rooms, group rooms, membership, read markers, and paginated history.
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final MessageService messageService;

    public RoomController(RoomService roomService, MessageService messageService) {
        this.roomService = roomService;
        this.messageService = messageService;
    }

    @PostMapping("/direct")
    public ResponseEntity<RoomResponse> createOrGetDirectRoom(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody CreateDirectRoomRequest request
    ) {
        return ResponseEntity.ok(roomService.createOrGetDirectRoom(principal.getId(), request.targetUserId()));
    }

    @PostMapping("/group")
    public ResponseEntity<RoomResponse> createGroupRoom(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody CreateGroupRoomRequest request
    ) {
        RoomResponse created = roomService.createGroupRoom(principal.getId(), request.name(), request.memberIds());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<RoomResponse>> getMyRooms(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roomService.getUserRooms(principal.getId()));
    }

    @GetMapping("/{roomId}")
    public ResponseEntity<RoomResponse> getRoom(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Long roomId
    ) {
        return ResponseEntity.ok(roomService.getRoomById(roomId, principal.getId()));
    }

    @PostMapping("/{roomId}/members")
    public ResponseEntity<RoomResponse> addMember(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Long roomId,
        @Valid @RequestBody AddMemberRequest request
    ) {
        return ResponseEntity.ok(roomService.addMemberToGroup(roomId, principal.getId(), request.userId()));
    }

    @PostMapping("/{roomId}/read")
    public ResponseEntity<Void> markRead(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Long roomId
    ) {
        roomService.markRoomAsRead(roomId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{roomId}/messages")
    public ResponseEntity<PageResponse<MessageResponse>> getMessages(
        @AuthenticationPrincipal UserPrincipal principal,
        @PathVariable Long roomId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "30") int size
    ) {
        return ResponseEntity.ok(messageService.getRoomMessages(roomId, principal.getId(), page, size));
    }
}
