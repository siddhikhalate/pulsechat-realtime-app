package com.chatapp.controller;

import com.chatapp.dto.UserResponse;
import com.chatapp.security.UserPrincipal;
import com.chatapp.service.PresenceService;
import com.chatapp.service.UserService;
import java.util.List;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * User directory, user search, and online presence snapshot endpoints.
 */
@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService userService;
    private final PresenceService presenceService;

    public UserController(UserService userService, PresenceService presenceService) {
        this.userService = userService;
        this.presenceService = presenceService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listUsers(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(value = "query", required = false) String query
    ) {
        return ResponseEntity.ok(userService.searchUsers(principal.getId(), query));
    }

    @GetMapping("/users/search")
    public ResponseEntity<List<UserResponse>> searchUsers(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(value = "query", defaultValue = "") String query
    ) {
        return ResponseEntity.ok(userService.searchUsers(principal.getId(), query));
    }

    @GetMapping("/presence")
    public ResponseEntity<Set<Long>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUserIds());
    }
}
