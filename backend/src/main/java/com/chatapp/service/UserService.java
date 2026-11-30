package com.chatapp.service;

import com.chatapp.dto.UserResponse;
import com.chatapp.entity.User;
import com.chatapp.repository.UserRepository;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides user directory and search results enriched with live online status.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PresenceService presenceService;

    public UserService(UserRepository userRepository, PresenceService presenceService) {
        this.userRepository = userRepository;
        this.presenceService = presenceService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> searchUsers(Long currentUserId, String query) {
        List<User> users = (query == null || query.isBlank())
            ? userRepository.findByIdNotOrderByDisplayNameAsc(currentUserId)
            : userRepository.searchUsers(currentUserId, query.trim());

        Set<Long> onlineIds = presenceService.getOnlineUserIds();
        return users.stream()
            .map(u -> new UserResponse(
                u.getId(),
                u.getUsername(),
                u.getEmail(),
                u.getDisplayName(),
                onlineIds.contains(u.getId())
            ))
            .toList();
    }
}
