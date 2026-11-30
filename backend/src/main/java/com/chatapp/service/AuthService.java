package com.chatapp.service;

import com.chatapp.dto.AuthResponse;
import com.chatapp.dto.LoginRequest;
import com.chatapp.dto.PresenceEvent;
import com.chatapp.dto.RegisterRequest;
import com.chatapp.dto.UserResponse;
import com.chatapp.entity.User;
import com.chatapp.exception.DuplicateResourceException;
import com.chatapp.exception.ResourceNotFoundException;
import com.chatapp.repository.UserRepository;
import com.chatapp.security.JwtService;
import com.chatapp.security.UserPrincipal;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles account registration, BCrypt credential login, JWT issuance, and logout presence cleanup.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final PresenceService presenceService;
    private final SimpMessagingTemplate messagingTemplate;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        PresenceService presenceService,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.presenceService = presenceService;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedUsername = request.username().trim().toLowerCase();
        String normalizedEmail = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new DuplicateResourceException("Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered");
        }

        User user = new User(
            normalizedUsername,
            normalizedEmail,
            request.displayName().trim(),
            passwordEncoder.encode(request.password())
        );
        User saved = userRepository.save(user);
        UserPrincipal principal = new UserPrincipal(saved);
        String token = jwtService.generateToken(principal);

        return new AuthResponse(
            token,
            "Bearer",
            jwtService.getExpirationMs(),
            toUserResponse(saved, false)
        );
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.usernameOrEmail().trim(), request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        String token = jwtService.generateToken(principal);
        boolean online = presenceService.isOnline(principal.getId());

        UserResponse userDto = new UserResponse(
            principal.getId(),
            principal.getUsername(),
            principal.getEmail(),
            principal.getDisplayName(),
            online
        );
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), userDto);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserResponse(user, presenceService.isOnline(user.getId()));
    }

    public void logout(UserPrincipal principal) {
        presenceService.markOffline(principal.getId());
        messagingTemplate.convertAndSend(
            "/topic/presence",
            new PresenceEvent(principal.getId(), principal.getUsername(), false)
        );
    }

    public UserResponse toUserResponse(User user, boolean online) {
        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getEmail(),
            user.getDisplayName(),
            online
        );
    }
}
