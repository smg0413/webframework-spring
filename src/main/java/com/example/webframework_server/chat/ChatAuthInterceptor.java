package com.example.webframework_server.chat;

// interceptor
// 통신 중간에 통신을 가로채서 특정한 로직을 수행함

import com.example.webframework_server.chat.entity.ChatRoom;
import com.example.webframework_server.chat.service.ChatRoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// ws stomp 통신에서 jwt 인식하는 로직
// jwt 검증 - Access Token
// 성공 -> 해당 연결에 사용자 정보 연결
// 실패 -> 연결 거부
@Component
@RequiredArgsConstructor
public class ChatAuthInterceptor implements ChannelInterceptor {

    private static final Pattern SEND_DESTINATION = Pattern.compile("/app/chat/rooms/([1-9][0-9]*)/send");
    private static final Pattern SUBSCRIBE_DESTINATION = Pattern.compile("/topic/chat/rooms/([1-9][0-9]*)");

    private final ChatRoomService chatRoomService;
    private final JwtDecoder jwtDecoder;


    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) { // 메세지가 처리되기 전
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        // STOMP 연결 요청일 때 JWT 검증
        if (StompCommand.CONNECT.equals(command)) {   // CONNECT, SEND, SUBSCRIBE ...
            String authorization = accessor.getFirstNativeHeader("Authorization");

            if (authorization == null || !authorization.startsWith("Bearer ")) {
                throw new BadCredentialsException("로그인이 필요합니다.");
            }

            String token = authorization.substring("Bearer ".length());

            // 기존 JwtConfig에 설정한 검증 실행
            Jwt jwt = jwtDecoder.decode(token);

            JwtAuthenticationToken authentication = new JwtAuthenticationToken(
                    jwt, List.of(), jwt.getSubject()
            );

            accessor.setUser(authentication);
        }

    if (command != StompCommand.SEND && command != StompCommand.SUBSCRIBE) {
        return message;
    }

    // 전송과 구독은 인증된 연결에서만 허용한다.
    if (!( accessor.getUser() instanceof JwtAuthenticationToken authentication) || !authentication.isAuthenticated()) {
        throw new BadCredentialsException("로그인이 필요합니다.");
    }

    // 만료시간 체크
    Instant expiresAt = authentication.getToken().getExpiresAt();

    if (expiresAt == null || Instant.now().isAfter(expiresAt)) {
        throw new BadCredentialsException("인증이 만료되었습니다.");
    }

    Pattern pattern = command == StompCommand.SEND ? SEND_DESTINATION: SUBSCRIBE_DESTINATION;

    Long roomId = extractRoomId(accessor.getDestination(), pattern);

        // 구독은 controller를 거치지 않으므로 여기서 권한 검사
        if (command == StompCommand.SUBSCRIBE) {
            Long accountId= Long.valueOf(authentication.getToken().getSubject());

            chatRoomService.checkSubsription(roomId, accountId);
        }
        // 전송의 가입 여부는 ChatRoomService에서 하고 있음
        return message;
    }

    private Long extractRoomId(String destination, Pattern pattern) {
        Matcher matcher = pattern.matcher(destination == null ? "" : destination);

        if (!matcher.matches()) {
            throw new AccessDeniedException("허용되지 않는 채팅 주소입니다.");
        }

        try {
            return Long.valueOf(matcher.group(1));
        } catch (NumberFormatException e) {
            throw new AccessDeniedException("올바르지 않는 채팅방 번호입니다.");
        }

    }
}