package com.chatapp.repository;

import com.chatapp.entity.RoomMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access layer for room membership and unread tracking.
 */
public interface RoomMemberRepository extends JpaRepository<RoomMember, Long> {

    Optional<RoomMember> findByRoomIdAndUserId(Long roomId, Long userId);

    boolean existsByRoomIdAndUserId(Long roomId, Long userId);

    @Query("SELECT rm FROM RoomMember rm JOIN FETCH rm.user WHERE rm.room.id = :roomId")
    List<RoomMember> findAllByRoomIdWithUser(@Param("roomId") Long roomId);

    @Query("SELECT rm FROM RoomMember rm JOIN FETCH rm.room WHERE rm.user.id = :userId")
    List<RoomMember> findAllByUserIdWithRoom(@Param("userId") Long userId);
}
