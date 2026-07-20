package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.PasswordUpdateRequest;
import com.onestroke.onestroke.dto.UserProfileUpdateRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.AuthService;
import com.onestroke.onestroke.vo.UserVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

    private final AuthService authService;

    @PutMapping("/me")
    public ApiResponse<UserVo> updateProfile(@Valid @RequestBody UserProfileUpdateRequest request) {
        return ApiResponse.ok(authService.updateProfile(SecurityUtils.currentUserId(), request));
    }

    @PatchMapping("/me/password")
    public ApiResponse<Void> updatePassword(@Valid @RequestBody PasswordUpdateRequest request) {
        authService.updatePassword(SecurityUtils.currentUserId(), request);
        return ApiResponse.ok(null);
    }
}
