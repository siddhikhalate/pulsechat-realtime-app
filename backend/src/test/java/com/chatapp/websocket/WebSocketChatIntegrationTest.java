package com.chatapp.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chatapp.dto.AuthResponse;
import com.chatapp.dto.CreateDirectRoomRequest;
import com.chatapp.dto.MessageResponse;
import com.chatapp.dto.RegisterRequest;
import com.chatapp.dto.RoomResponse;
import com.chatapp.dto.SendMessageRequest;
import com.chatapp.service.AuthService;
import com.chatapp.service.RoomService;
import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketChatIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private AuthService authService;

    @Autowired
    private RoomService roomService;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Test
    void unauthenticatedStompConnectIsRejected_andAuthenticatedMembersExchangeMessages() throws Exception {
        AuthResponse sender = authService.register(
            new RegisterRequest("ws_sender", "wssender@test.com", "WS Sender", "Pass@1234")
        );
        AuthResponse receiver = authService.register(
            new RegisterRequest("ws_receiver", "wsreceiver@test.com", "WS Receiver", "Pass@1234")
        );
        RoomResponse room = roomService.createOrGetDirectRoom(
            sender.user().id(),
            new CreateDirectRoomRequest(receiver.user().id()).targetUserId()
        );

        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);

        String wsUrl = "ws://localhost:" + port + "/ws";

        // 1. Connect without JWT must fail
        assertThatThrownBy(() -> stompClient
            .connectAsync(wsUrl, new WebSocketHttpHeaders(), new StompHeaders(), new StompSessionHandlerAdapter() {})
            .get(5, TimeUnit.SECONDS))
            .isInstanceOf(Exception.class);

        // 2. Connect sender and receiver with valid JWTs
        StompHeaders senderHeaders = new StompHeaders();
        senderHeaders.add("Authorization", "Bearer " + sender.accessToken());
        StompSession senderSession = stompClient
            .connectAsync(wsUrl, new WebSocketHttpHeaders(), senderHeaders, new StompSessionHandlerAdapter() {})
            .get(5, TimeUnit.SECONDS);

        StompHeaders receiverHeaders = new StompHeaders();
        receiverHeaders.add("Authorization", "Bearer " + receiver.accessToken());
        StompSession receiverSession = stompClient
            .connectAsync(wsUrl, new WebSocketHttpHeaders(), receiverHeaders, new StompSessionHandlerAdapter() {})
            .get(5, TimeUnit.SECONDS);

        BlockingQueue<MessageResponse> received = new LinkedBlockingQueue<>();
        receiverSession.subscribe("/topic/rooms." + room.id(), new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return MessageResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.offer((MessageResponse) payload);
            }
        });

        // Allow subscription frame to register before sending
        Thread.sleep(250);

        senderSession.send("/app/chat.send", new SendMessageRequest(room.id(), "Hello over STOMP!", "ws-uuid-1"));

        MessageResponse msg = received.poll(5, TimeUnit.SECONDS);
        assertThat(msg).isNotNull();
        assertThat(msg.content()).isEqualTo("Hello over STOMP!");
        assertThat(msg.senderUsername()).isEqualTo("ws_sender");
        assertThat(msg.roomId()).isEqualTo(room.id());

        senderSession.disconnect();
        receiverSession.disconnect();
    }
}
