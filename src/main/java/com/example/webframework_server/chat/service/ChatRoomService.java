package com.example.webframework_server.chat.service;

import com.example.webframework_server.chat.Repository.ChatMessageRepository;
import com.example.webframework_server.chat.Repository.ChatRoomLikeRepository;
import com.example.webframework_server.chat.Repository.ChatRoomMemberRepository;
import com.example.webframework_server.chat.Repository.ChatRoomRepository;
import com.example.webframework_server.chat.dto.ChatRoomCreateRequest;
import com.example.webframework_server.chat.dto.ChatRoomCreateResponse;
import com.example.webframework_server.chat.dto.ChatRoomResponse;
import com.example.webframework_server.chat.entity.ChatRoom;
import com.example.webframework_server.chat.entity.ChatRoomMember;
import com.example.webframework_server.user.UserAccount;
import com.example.webframework_server.user.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatRoomMemberRepository chatRoomMemberRepository;
    private final ChatRoomLikeRepository chatRoomLikeRepository;
    private final UserAccountRepository userAccountRepository;


    private final PasswordEncoder passwordEncoder;

    public ChatRoomCreateResponse create(Long accountId, ChatRoomCreateRequest request) {
        // 1. 로그인한 회원 확인
        UserAccount owner = userAccountRepository.findByIdAndDeleted(accountId, false)
                .orElseThrow(()-> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용할 수 없는 계정입니다."));

        // 2. 비밀번호가 있으면 해시 생성
        String passwordHash = null;
        String password = request.password();

        if (password != null && !password.isBlank()) {
            // BCrypt의 입력제한
            if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw  new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
            }

            passwordHash = passwordEncoder.encode(password);
        }

        // 3. 채팅방 저장
        ChatRoom chatRoom = chatRoomRepository.save(
                new ChatRoom(
                        request.name(), request.description(), owner, passwordHash
                )
        );

        // 4. 방장도 가입 명부에 등록
        chatRoomMemberRepository.save(
                new ChatRoomMember(chatRoom, owner)
        );

        return new ChatRoomCreateResponse(chatRoom.getId());
    }

    // get methods
    @Transactional(readOnly = true)
    public List<ChatRoomResponse> getRooms() {
        return chatRoomRepository.findByDeletedFalseOrderByIdDesc()
                .stream()
                .map(chatRoom -> new ChatRoomResponse(
                        chatRoom.getId(),
                        chatRoom.getName(),
                        chatRoom.getDescription(),
                        chatRoomMemberRepository.countByChatRoom_IdAndDeletedFalse(chatRoom.getId()),
                        chatRoom.getLikeCount(),
                        chatRoom.getPasswordHash() != null,
                        chatRoom.getCreated()
                ))
                .toList();
    }


}
