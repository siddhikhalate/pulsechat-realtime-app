package com.chatapp.config;

import com.chatapp.entity.ChatRoom;
import com.chatapp.entity.Message;
import com.chatapp.entity.RoomMember;
import com.chatapp.entity.RoomRole;
import com.chatapp.entity.RoomType;
import com.chatapp.entity.User;
import com.chatapp.repository.ChatRoomRepository;
import com.chatapp.repository.MessageRepository;
import com.chatapp.repository.RoomMemberRepository;
import com.chatapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds two demo accounts (alex and priya) and a sample room so recruiters can test live chat immediately.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
        UserRepository userRepository,
        ChatRoomRepository chatRoomRepository,
        RoomMemberRepository roomMemberRepository,
        MessageRepository messageRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
        this.messageRepository = messageRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User alex = ensureUser("alex", "alex@chatapp.dev", "Alex Morgan", "Demo@1234");
        User priya = ensureUser("priya", "priya@chatapp.dev", "Priya Sharma", "Demo@1234");

        if (!chatRoomRepository.existsByNameAndType("General Lounge", RoomType.GROUP)) {
            ChatRoom lounge = chatRoomRepository.save(new ChatRoom("General Lounge", RoomType.GROUP, null, alex));
            roomMemberRepository.save(new RoomMember(lounge, alex, RoomRole.ADMIN));
            roomMemberRepository.save(new RoomMember(lounge, priya, RoomRole.MEMBER));
            messageRepository.save(new Message(lounge, alex, "Welcome to Real-Time Chat! Open another tab as Priya to test live messaging.", "seed-msg-1"));
            messageRepository.save(new Message(lounge, priya, "Hi! Messages here persist in PostgreSQL and online dots sync via Redis.", "seed-msg-2"));
            log.info("Seeded demo accounts (alex, priya) and General Lounge room.");
        }
    }

    private User ensureUser(String username, String email, String displayName, String rawPassword) {
        return userRepository.findByUsernameIgnoreCase(username)
            .orElseGet(() -> userRepository.save(
                new User(username, email, displayName, passwordEncoder.encode(rawPassword))
            ));
    }
}
