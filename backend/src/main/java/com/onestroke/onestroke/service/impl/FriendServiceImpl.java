package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.FriendRequestCreateRequest;
import com.onestroke.onestroke.mapper.FriendMapper;
import com.onestroke.onestroke.mapper.UserMapper;
import com.onestroke.onestroke.pojo.FriendRequest;
import com.onestroke.onestroke.pojo.User;
import com.onestroke.onestroke.realtime.RealtimeEvent;
import com.onestroke.onestroke.realtime.RealtimeEventPublisher;
import com.onestroke.onestroke.service.ChatService;
import com.onestroke.onestroke.service.FriendService;
import com.onestroke.onestroke.service.NotificationService;
import com.onestroke.onestroke.vo.FriendAcceptVo;
import com.onestroke.onestroke.vo.FriendRequestPageVo;
import com.onestroke.onestroke.vo.FriendRequestVo;
import com.onestroke.onestroke.vo.FriendVo;
import com.onestroke.onestroke.vo.UserSearchPageVo;
import com.onestroke.onestroke.vo.UserVo;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class FriendServiceImpl implements FriendService {

    private static final Set<String> REQUEST_STATUSES = Set.of("pending", "accepted", "rejected");

    private final FriendMapper friendMapper;
    private final UserMapper userMapper;
    private final ChatService chatService;
    private final NotificationService notificationService;
    private final RealtimeEventPublisher realtimeEventPublisher;

    @Override
    @Transactional(readOnly = true)
    public UserSearchPageVo searchUsers(Long userId, String keyword, String role, int page, int size) {
        validatePage(page, size);
        if (StringUtils.hasText(role) && !Set.of("student", "teacher").contains(role)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid role");
        }
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedRole = StringUtils.hasText(role) ? role : null;
        int offset = (page - 1) * size;
        List<UserVo> items = userMapper.search(userId, normalizedKeyword, normalizedRole, offset, size)
                .stream().map(this::toUserVo).toList();
        return new UserSearchPageVo(items,
                userMapper.countSearch(userId, normalizedKeyword, normalizedRole), page, size);
    }

    @Override
    @Transactional
    public FriendRequestVo createRequest(Long userId, FriendRequestCreateRequest request) {
        Long targetUserId = request.getTargetUserId();
        if (userId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Cannot send a friend request to yourself");
        }
        List<Long> lockedUserIds = lockUserPair(userId, targetUserId);
        if (lockedUserIds.size() != 2) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Target user not found");
        }
        User target = userMapper.findById(targetUserId);
        if (target == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Target user not found");
        }
        if (friendMapper.areFriends(userId, targetUserId)) {
            throw new BusinessException(ErrorCode.CONFLICT, "Users are already friends");
        }
        if (friendMapper.findPendingBetween(userId, targetUserId) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "A pending friend request already exists");
        }

        FriendRequest friendRequest = new FriendRequest();
        friendRequest.setRequesterId(userId);
        friendRequest.setRecipientId(targetUserId);
        friendRequest.setMessage(request.getMessage());
        friendRequest.setStatus("pending");
        friendMapper.insertRequest(friendRequest);

        User requester = requireUser(userId);
        notificationService.create(targetUserId, userId, "friend",
                requester.getName() + " 请求添加你为好友", "friend_request", friendRequest.getId());

        realtimeEventPublisher.publishAfterCommit(List.of(targetUserId), "friends", RealtimeEvent.of(
                "FRIEND_REQUEST_CREATED", Map.of("requestId", friendRequest.getId(), "requesterId", userId)));
        return toRequestVo(friendRequest, target);
    }

    @Override
    @Transactional(readOnly = true)
    public FriendRequestPageVo listRequests(Long userId, String type, String status, int page, int size) {
        validatePage(page, size);
        if (!Set.of("received", "sent").contains(type)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid request type");
        }
        if (StringUtils.hasText(status) && !REQUEST_STATUSES.contains(status)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid request status");
        }
        String normalizedStatus = StringUtils.hasText(status) ? status : null;
        int offset = (page - 1) * size;
        return new FriendRequestPageVo(
                friendMapper.listRequests(userId, type, normalizedStatus, offset, size),
                friendMapper.countRequests(userId, type, normalizedStatus), page, size);
    }

    @Override
    @Transactional
    public FriendAcceptVo accept(Long userId, Long requestId) {
        FriendRequest request = transitionWithPairLock(userId, requestId, "accepted");
        friendMapper.insertFriendship(request.getRequesterId(), request.getRecipientId());
        friendMapper.insertFriendship(request.getRecipientId(), request.getRequesterId());
        Long conversationId = chatService.ensureDirectConversation(request.getRequesterId(), request.getRecipientId());

        FriendVo requester = toFriendVo(requireUser(request.getRequesterId()));
        List<Long> participants = List.of(request.getRequesterId(), request.getRecipientId());
        realtimeEventPublisher.publishAfterCommit(participants, "friends", RealtimeEvent.of(
                "FRIEND_REQUEST_ACCEPTED", Map.of("requestId", requestId, "conversationId", conversationId)));
        realtimeEventPublisher.publishAfterCommit(participants, "chat", RealtimeEvent.of(
                "CONVERSATION_CREATED", Map.of("conversationId", conversationId)));
        return new FriendAcceptVo("accepted", requester, conversationId);
    }

    @Override
    @Transactional
    public FriendRequestVo reject(Long userId, Long requestId) {
        FriendRequest request = transitionWithPairLock(userId, requestId, "rejected");
        User requester = requireUser(request.getRequesterId());
        realtimeEventPublisher.publishAfterCommit(List.of(request.getRequesterId()), "friends", RealtimeEvent.of(
                "FRIEND_REQUEST_REJECTED", Map.of("requestId", requestId)));
        return toRequestVo(request, requester);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FriendVo> listFriends(Long userId) {
        return friendMapper.listFriends(userId);
    }

    @Override
    @Transactional
    public void removeFriend(Long userId, Long friendUserId) {
        if (userId.equals(friendUserId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid friend user");
        }
        if (!friendMapper.areFriends(userId, friendUserId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Friendship not found");
        }
        friendMapper.deleteFriendship(userId, friendUserId);
        realtimeEventPublisher.publishAfterCommit(List.of(userId, friendUserId), "friends", RealtimeEvent.of(
                "FRIEND_REMOVED", Map.of("userId", userId, "friendUserId", friendUserId)));
    }

    private FriendRequest transitionWithPairLock(Long userId, Long requestId, String toStatus) {
        FriendRequest snapshot = friendMapper.findRequestByIdForUpdate(requestId);
        if (snapshot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Friend request not found");
        }
        lockUserPair(snapshot.getRequesterId(), snapshot.getRecipientId());
        FriendRequest current = friendMapper.findRequestById(requestId);
        validateProcessableRequest(userId, current);
        if (friendMapper.transitionRequest(requestId, userId, "pending", toStatus) == 1) {
            current.setStatus(toStatus);
            return current;
        }
        current = friendMapper.findRequestById(requestId);
        validateProcessableRequest(userId, current);
        throw new BusinessException(ErrorCode.CONFLICT, "Friend request has already been processed");
    }

    private void validateProcessableRequest(Long userId, FriendRequest current) {
        if (current == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Friend request not found");
        }
        if (!userId.equals(current.getRecipientId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Only the recipient can process this request");
        }
        if (!"pending".equals(current.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Friend request has already been processed");
        }
    }

    private List<Long> lockUserPair(Long userA, Long userB) {
        long first = Math.min(userA, userB);
        long second = Math.max(userA, userB);
        return friendMapper.lockUsersForUpdate(first, second);
    }

    private User requireUser(Long id) {
        User user = userMapper.findById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "User not found");
        }
        return user;
    }

    private FriendRequestVo toRequestVo(FriendRequest request, User otherUser) {
        FriendRequestVo vo = new FriendRequestVo();
        vo.setId(request.getId());
        vo.setMessage(request.getMessage());
        vo.setStatus(request.getStatus());
        vo.setUser(toUserVo(otherUser));
        vo.setCreatedAt(request.getCreatedAt());
        vo.setUpdatedAt(request.getUpdatedAt());
        return vo;
    }

    private UserVo toUserVo(User user) {
        UserVo vo = new UserVo();
        vo.setId(user.getId());
        vo.setName(user.getName());
        vo.setRole(user.getRole());
        vo.setGrade(user.getGrade());
        vo.setSchool(user.getSchool());
        vo.setAvatarText(user.getAvatarText());
        return vo;
    }

    private FriendVo toFriendVo(User user) {
        FriendVo vo = new FriendVo();
        vo.setId(user.getId());
        vo.setName(user.getName());
        vo.setRole(user.getRole());
        vo.setGrade(user.getGrade());
        vo.setSchool(user.getSchool());
        vo.setAvatarText(user.getAvatarText());
        return vo;
    }

    private void validatePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Invalid pagination");
        }
    }
}
