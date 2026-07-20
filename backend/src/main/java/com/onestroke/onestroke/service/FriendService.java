package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.FriendRequestCreateRequest;
import com.onestroke.onestroke.vo.FriendAcceptVo;
import com.onestroke.onestroke.vo.FriendRequestPageVo;
import com.onestroke.onestroke.vo.FriendRequestVo;
import com.onestroke.onestroke.vo.FriendVo;
import com.onestroke.onestroke.vo.UserSearchPageVo;
import java.util.List;

public interface FriendService {
    UserSearchPageVo searchUsers(Long userId, String keyword, String role, int page, int size);
    FriendRequestVo createRequest(Long userId, FriendRequestCreateRequest request);
    FriendRequestPageVo listRequests(Long userId, String type, String status, int page, int size);
    FriendAcceptVo accept(Long userId, Long requestId);
    FriendRequestVo reject(Long userId, Long requestId);
    List<FriendVo> listFriends(Long userId);
    void removeFriend(Long userId, Long friendUserId);
}
