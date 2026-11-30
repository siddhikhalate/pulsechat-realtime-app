package com.chatapp.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatapp.dto.CreateDirectRoomRequest;
import com.chatapp.dto.CreateGroupRoomRequest;
import com.chatapp.dto.RegisterRequest;
import com.chatapp.dto.SendMessageRequest;
import com.chatapp.service.MessageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoomAndMessageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MessageService messageService;

    @Test
    void nonMemberGets403_andMemberGetsPaginatedMessagesAndUnreadCount() throws Exception {
        AuthPair userA = registerUser("user_a", "a@test.com", "User A");
        AuthPair userB = registerUser("user_b", "b@test.com", "User B");
        AuthPair outsider = registerUser("outsider", "o@test.com", "Outsider");

        // Create direct room between A and B
        MvcResult dmResult = mockMvc.perform(post("/api/rooms/direct")
                .header("Authorization", "Bearer " + userA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateDirectRoomRequest(userB.userId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("DIRECT"))
            .andReturn();
        long roomId = objectMapper.readTree(dmResult.getResponse().getContentAsString()).get("id").asLong();

        // Send 3 messages from A -> B
        messageService.sendMessage(userA.userId(), new SendMessageRequest(roomId, "Msg 1", "c-1"));
        messageService.sendMessage(userA.userId(), new SendMessageRequest(roomId, "Msg 2", "c-2"));
        messageService.sendMessage(userA.userId(), new SendMessageRequest(roomId, "Msg 3", "c-3"));

        // Outsider cannot read room or messages (403 Forbidden)
        mockMvc.perform(get("/api/rooms/" + roomId)
                .header("Authorization", "Bearer " + outsider.token()))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/rooms/" + roomId + "/messages")
                .header("Authorization", "Bearer " + outsider.token()))
            .andExpect(status().isForbidden());

        // User B sees unreadCount = 3
        mockMvc.perform(get("/api/rooms")
                .header("Authorization", "Bearer " + userB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].unreadCount").value(3));

        // User B marks room as read -> unreadCount becomes 0
        mockMvc.perform(post("/api/rooms/" + roomId + "/read")
                .header("Authorization", "Bearer " + userB.token()))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/rooms")
                .header("Authorization", "Bearer " + userB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].unreadCount").value(0));

        // Pagination check: page 0 size 2 hasNext = true
        mockMvc.perform(get("/api/rooms/" + roomId + "/messages?page=0&size=2")
                .header("Authorization", "Bearer " + userB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.hasNext").value(true));

        // Group room creation returns 201 Created
        mockMvc.perform(post("/api/rooms/group")
                .header("Authorization", "Bearer " + userA.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateGroupRoomRequest("Team Chat", List.of(userB.userId())))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.type").value("GROUP"))
            .andExpect(jsonPath("$.name").value("Team Chat"));
    }

    private AuthPair registerUser(String username, String email, String displayName) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RegisterRequest(username, email, displayName, "Pass@1234"))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return new AuthPair(json.get("user").get("id").asLong(), json.get("accessToken").asText());
    }

    private record AuthPair(long userId, String token) {}
}
