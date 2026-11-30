package com.chatapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.SendMessageRequest;
import com.chatapp.entity.ChatRoom;
import com.chatapp.entity.Message;
import com.chatapp.entity.RoomMember;
import com.chatapp.entity.RoomRole;
import com.chatapp.entity.RoomType;
import com.chatapp.entity.User;
import com.chatapp.repository.MessageRepository;
import com.chatapp.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock
    private MessageRepository messageRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoomService roomService;

    private MessageService messageService;
    private User sender;
    private ChatRoom room;
    private RoomMember member;

    @BeforeEach
    void setUp() {
        messageService = new MessageService(messageRepository, userRepository, roomService);
        sender = new User("alex", "alex@chatapp.dev", "Alex Morgan", "hash");
        ReflectionTestUtils.setField(sender, "id", 1L);

        room = new ChatRoom("Lounge", RoomType.GROUP, null, sender);
        ReflectionTestUtils.setField(room, "id", 10L);

        member = new RoomMember(room, sender, RoomRole.ADMIN);
    }

    @Test
    void sendMessage_persistsNewMessage() {
        when(roomService.assertMember(10L, 1L)).thenReturn(member);
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(messageRepository.findBySenderIdAndClientMessageId(1L, "uuid-1")).thenReturn(Optional.empty());
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "id", 100L);
            return m;
        });

        MessageResponse response = messageService.sendMessage(1L, new SendMessageRequest(10L, "  Hello!  ", "uuid-1"));

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.content()).isEqualTo("Hello!");
        assertThat(response.senderUsername()).isEqualTo("alex");
        verify(messageRepository).save(any(Message.class));
    }

    @Test
    void sendMessage_duplicateClientId_returnsExistingWithoutSaving() {
        Message existing = new Message(room, sender, "Hello!", "uuid-1");
        ReflectionTestUtils.setField(existing, "id", 99L);

        when(roomService.assertMember(10L, 1L)).thenReturn(member);
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(messageRepository.findBySenderIdAndClientMessageId(1L, "uuid-1")).thenReturn(Optional.of(existing));

        MessageResponse response = messageService.sendMessage(1L, new SendMessageRequest(10L, "Hello!", "uuid-1"));

        assertThat(response.id()).isEqualTo(99L);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void sendMessage_nonMember_throwsAccessDenied() {
        when(roomService.assertMember(10L, 999L)).thenThrow(new AccessDeniedException("Not a member"));

        assertThatThrownBy(() -> messageService.sendMessage(999L, new SendMessageRequest(10L, "Hi", "uuid-2")))
            .isInstanceOf(AccessDeniedException.class);
        verify(messageRepository, never()).save(any());
    }
}
