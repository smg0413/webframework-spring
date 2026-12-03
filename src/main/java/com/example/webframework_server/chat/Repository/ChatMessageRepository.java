package com.example.webframework_server.chat.Repository;

import com.example.webframework_server.chat.entity.ChatMessage;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    // 메세지 불러오기
    // 나중에 페이징 처리 size, page, offset
        // N size : N개씩 불러온다
        // n page : n번쨰 페이지를 불러온다

    // 해당 방의 최근 메세지 50개
    @EntityGraph(attributePaths = { "userAccount", "userAccount.avatar" })
    List<ChatMessage> findTop50ByChatRoom_IdAndDeletedFalseOrderByIdDesc(Long chatRoomId);


}
