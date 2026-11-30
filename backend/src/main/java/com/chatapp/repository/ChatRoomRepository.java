package com.chatapp.repository;

import com.chatapp.entity.ChatRoom;
import com.chatapp.entity.RoomType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access layer for ChatRoom entities.
 */
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    Optional<ChatRoom> findByDirectKey(String directKey);

    boolean existsByNameAndType(String name, RoomType type);
}
