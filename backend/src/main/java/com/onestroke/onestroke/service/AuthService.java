package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.LoginRequest;
import com.onestroke.onestroke.dto.RegisterRequest;
import com.onestroke.onestroke.vo.AuthResponse;
import com.onestroke.onestroke.vo.UserVo;

public interface AuthService {
    AuthResponse login(LoginRequest request);

    AuthResponse register(RegisterRequest request);

    UserVo currentUser(Long userId);
}
