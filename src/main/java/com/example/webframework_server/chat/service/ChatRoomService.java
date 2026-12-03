package com.example.webframework_server.chat.service;

import com.example.webframework_server.chat.Repository.ChatMessageRepository;
import com.example.webframework_server.chat.Repository.ChatRoomLikeRepository;
import com.example.webframework_server.chat.Repository.ChatRoomMemberRepository;
import com.example.webframework_server.chat.Repository.ChatRoomRepository;
import com.example.webframework_server.chat.dto.*;
import com.example.webframework_server.chat.entity.ChatMessage;
import com.example.webframework_server.chat.entity.ChatRoom;
import com.example.webframework_server.chat.entity.ChatRoomMember;
import com.example.webframework_server.user.Avatar;
import com.example.webframework_server.user.UserAccount;
import com.example.webframework_server.user.UserAccountRepository;
import com.example.webframework_server.user.dto.AvatarResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static java.util.stream.Collectors.toList;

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

    // 최신 메세지 불러오기
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getMessages(Long roomId, Long accountId) {
        checkSubsription(roomId, accountId);

        return chatMessageRepository.findTop50ByChatRoom_IdAndDeletedFalseOrderByIdDesc(roomId)
                .stream()
                .map(this::toResponse
                        //        chatMessage -> new ChatRoomResponse()


                )
                .toList();
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        UserAccount author = message.getUserAccount();
        Avatar avatar = author.getAvatar();

        AvatarResponse avatarResponse = null;

        if (author != null) {
            avatarResponse = new AvatarResponse(
                    avatar.getId(), avatar.getSrc(), avatar.getBgColor()
            );
        }

        return new ChatMessageResponse(
                message.getId(),
                message.getChatRoom().getId(),
                author.getId(),
                author.getNickname(),
                message.getContent(),
                message.getCreated(),
                avatarResponse
        );
    }

    // 구독 권한 검사
    @Transactional(readOnly = true)
    public void checkSubsription(Long roomId, Long userAccoutId) {
        ChatRoomMember member = chatRoomMemberRepository.findByChatRoom_IdAndUserAccount_Id(roomId, userAccoutId)
                .orElseThrow(() -> new AccessDeniedException("가입한 채팅방만 구독할 수 있습니다."));

        if (member.getDeleted() || member.getChatRoom().getDeleted()|| member.getUserAccount().getDeleted()){
            throw new AccessDeniedException("사용할 수 없는 채팅방 또는 계정입니다.");
        }
    }

    @Transactional
    public ChatMessageResponse save(Long roomId, Long accountId, ChatRequest request) {
        // 작성자 확인 -> 방 확인 -> 가입 여부 -> 저장 -> 응답
        UserAccount userAccount = userAccountRepository.findByIdAndDeleted(accountId, false)
                .orElseThrow(()-> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용할 수 없는 계정입니다."));

        ChatRoom chatRoom = chatRoomRepository.findByIdAndDeletedFalse(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 채팅방입니다."));

        ChatRoomMember member = chatRoomMemberRepository.findByChatRoom_IdAndUserAccount_Id(roomId, accountId)
                .orElse(null);

        boolean joined = chatRoomMemberRepository.existsByChatRoom_IdAndUserAccount_IdAndDeletedFalse(roomId, accountId);

        if (!joined) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "가입한 채팅방에만 메세지를 보낼 수 있습니다.");
        }

        ChatMessage chatMessage = chatMessageRepository.save(
                new ChatMessage(chatRoom, userAccount, request.content())
        );

        Avatar avatar = userAccount.getAvatar();
        AvatarResponse avatarResponse = null;

        if (avatar != null) {
            avatarResponse = new AvatarResponse(
                    avatar.getId(), avatar.getSrc(), avatar.getBgColor()
            );
        }

        return new ChatMessageResponse(
                chatMessage.getId(), chatRoom.getId(), userAccount.getId(),
                userAccount.getNickname(), chatMessage.getContent(), chatMessage.getCreated(),
                avatarResponse);
    }

    public void join(Long roomId, Long accountId, ChatRoomJoinRequest request) {
        // 1. 회원 확인 -> Exception
        UserAccount userAccount = userAccountRepository.findByIdAndDeleted(accountId, false)
                .orElseThrow(()-> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용할 수 없는 계정입니다."));

        // 2. 채팅방 확인 -> Exception
        ChatRoom chatRoom = chatRoomRepository.findByIdAndDeletedFalse(roomId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 채팅방입니다."));

        // 3. 가입 여부
        ChatRoomMember member = chatRoomMemberRepository.findByChatRoom_IdAndUserAccount_Id(roomId, accountId)
                .orElse(null);

        // 3-1. 이미 가입되어있으면 작업 종료 -> return
        if (member != null && !member.getDeleted()) {
            return;
        }


        // 가입이 안된 경우
        // 4. 비밀번호 검증 (비밀번호가 있는 방이면) -> 비밀번호 틀리면 Exception
        if (chatRoom.getPasswordHash() != null) {
            if (
                    request.password() == null
                            || request.password().getBytes(StandardCharsets.UTF_8).length > 72
                            || !passwordEncoder.matches(request.password(), chatRoom.getPasswordHash())


            ){
                throw  new ResponseStatusException(HttpStatus.FORBIDDEN, "비밀번호가 올바르지 않습니다.");
            }
        }

        // 5. 가입 (신규 가입, 탈퇴 - > 복구)
        if (member == null) {   // 신규
            chatRoomMemberRepository.save(
                    new ChatRoomMember(chatRoom, userAccount)
            );
        } else {    // 가입했다가 탈퇴함(deleted=true)
            member.restore();
        }

    }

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