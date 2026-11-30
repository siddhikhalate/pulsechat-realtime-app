package com.chatapp.repository;

import com.chatapp.entity.Message;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access layer for persisted messages with pagination and duplicate protection.
 */
public interface MessageRepository extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = {"sender"})
    Page<Message> findByRoomIdOrderByCreatedAtDesc(Long roomId, Pageable pageable);

    @EntityGraph(attributePaths = {"sender"})
    Optional<Message> findTopByRoomIdOrderByCreatedAtDesc(Long roomId);

    @EntityGraph(attributePaths = {"sender"})
    Optional<Message> findBySenderIdAndClientMessageId(Long senderId, String clientMessageId);

    long countByRoomIdAndCreatedAtAfterAndSenderIdNot(Long roomId, Instant after, Long senderId);
}
