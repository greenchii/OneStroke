package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.FriendRequestCreateRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.FriendService;
import com.onestroke.onestroke.vo.FriendAcceptVo;
import com.onestroke.onestroke.vo.FriendRequestPageVo;
import com.onestroke.onestroke.vo.FriendRequestVo;
import com.onestroke.onestroke.vo.FriendVo;
import com.onestroke.onestroke.vo.UserSearchPageVo;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class FriendController {

    private final FriendService friendService;

    @GetMapping("/api/users/search")
    public ApiResponse<UserSearchPageVo> searchUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(friendService.searchUsers(SecurityUtils.currentUserId(), keyword, role, page, size));
    }

    @PostMapping("/api/friend-requests")
    public ApiResponse<FriendRequestVo> createRequest(@Valid @RequestBody FriendRequestCreateRequest request) {
        return ApiResponse.ok(friendService.createRequest(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/api/friend-requests")
    public ApiResponse<FriendRequestPageVo> listRequests(
            @RequestParam(defaultValue = "received") String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(friendService.listRequests(
                SecurityUtils.currentUserId(), type, status, page, size));
    }

    @PutMapping("/api/friend-requests/{id}/accept")
    public ApiResponse<FriendAcceptVo> accept(@PathVariable Long id) {
        return ApiResponse.ok(friendService.accept(SecurityUtils.currentUserId(), id));
    }

    @PutMapping("/api/friend-requests/{id}/reject")
    public ApiResponse<FriendRequestVo> reject(@PathVariable Long id) {
        return ApiResponse.ok(friendService.reject(SecurityUtils.currentUserId(), id));
    }

    @GetMapping("/api/friends")
    public ApiResponse<List<FriendVo>> listFriends() {
        return ApiResponse.ok(friendService.listFriends(SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/api/friends/{friendUserId}")
    public ApiResponse<Map<String, Object>> removeFriend(@PathVariable Long friendUserId) {
        Long userId = SecurityUtils.currentUserId();
        friendService.removeFriend(userId, friendUserId);
        return ApiResponse.ok(Map.of("removed", true, "friendUserId", friendUserId));
    }
}
