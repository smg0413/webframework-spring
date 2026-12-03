package com.example.webframework_server.chat.controller;

import com.example.webframework_server.chat.dto.ChatMessageResponse;
import com.example.webframework_server.chat.dto.ChatRequest;
import com.example.webframework_server.chat.dto.ChatResponse;
import com.example.webframework_server.chat.service.ChatRoomService;
import com.example.webframework_server.user.Avatar;
import com.example.webframework_server.user.UserAccount;
import com.example.webframework_server.user.UserAccountRepository;
import com.example.webframework_server.user.UserAccountService;
import com.example.webframework_server.user.dto.AvatarResponse;
import com.example.webframework_server.user.dto.MeResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.Instant;

@Controller
@RequiredArgsConstructor
public class ChatController {

    // STOMP 주소 방별로 구분
    // 전송: /app/chat/rooms/{roomId}/send
    // 구독: /topic/chat/rooms/{roomId}


    private final UserAccountService userAccountService;
    private final ChatRoomService chatRoomService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat/rooms/{roomId}/send")   // 클라이언트가 chat.send로 보낸 매세지
    public void send(@DestinationVariable("roomId") Long roomId, @Valid ChatRequest request, Principal principal) {
        JwtAuthenticationToken authentication = (JwtAuthenticationToken) principal;
        Jwt jwt = authentication.getToken();

        Long accountId = Long.valueOf(jwt.getSubject());

        ChatMessageResponse response = chatRoomService.save(roomId, accountId, request);

        messagingTemplate.convertAndSend(
                "/topic/chat/rooms/" + roomId, response
        );
    }
    
}
