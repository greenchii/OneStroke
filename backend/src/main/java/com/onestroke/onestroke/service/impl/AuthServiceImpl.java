package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.LoginRequest;
import com.onestroke.onestroke.dto.PasswordUpdateRequest;
import com.onestroke.onestroke.dto.RegisterRequest;
import com.onestroke.onestroke.dto.UserProfileUpdateRequest;
import com.onestroke.onestroke.pojo.User;
import com.onestroke.onestroke.mapper.UserMapper;
import com.onestroke.onestroke.security.JwtService;
import com.onestroke.onestroke.service.AuthService;
import com.onestroke.onestroke.vo.AuthResponse;
import com.onestroke.onestroke.vo.UserVo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userMapper.findByAccount(request.getAccount());
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid account or password");
        }
        return authResponse(user);
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userMapper.findByAccount(request.getAccount()) != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "Account already exists");
        }
        User user = new User();
        user.setAccount(request.getAccount());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setName(StringUtils.hasText(request.getName()) ? request.getName() : request.getAccount());
        user.setPhone(request.getPhone());
        user.setGrade("三年级");
        user.setSchool("北京市示例小学");
        user.setLevel("Lv.1 书法新手");
        user.setFollowing(0);
        user.setFollowers(0);
        user.setWorks(0);
        user.setAvatarText(user.getName().substring(0, 1));
        user.setRole(StringUtils.hasText(request.getRole()) ? request.getRole() : "student");
        user.setNotificationEnabled(true);
        userMapper.insert(user);
        return authResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserVo currentUser(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "User not found");
        }
        return toVo(user);
    }

    @Override
    @Transactional
    public UserVo updateProfile(Long userId, UserProfileUpdateRequest request) {
        User user = findUser(userId);
        user.setName(request.getName());
        user.setGrade(request.getGrade());
        user.setSchool(request.getSchool());
        user.setEmail(request.getEmail());
        user.setNotificationEnabled(request.getNotificationEnabled() == null ? true : request.getNotificationEnabled());
        user.setAvatarText(user.getName().substring(0, 1));
        userMapper.updateProfile(user);
        return toVo(userMapper.findById(userId));
    }

    @Override
    @Transactional
    public void updatePassword(Long userId, PasswordUpdateRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Old password is incorrect");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Password confirmation does not match");
        }
        userMapper.updatePassword(userId, passwordEncoder.encode(request.getNewPassword()));
    }

    private User findUser(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "User not found");
        }
        return user;
    }

    private AuthResponse authResponse(User user) {
        return new AuthResponse(jwtService.generateToken(user.getId(), user.getAccount()), toVo(user));
    }

    private UserVo toVo(User user) {
        UserVo vo = new UserVo();
        vo.setId(user.getId());
        vo.setName(user.getName());
        vo.setPhone(user.getPhone());
        vo.setGrade(user.getGrade());
        vo.setSchool(user.getSchool());
        vo.setLevel(user.getLevel());
        vo.setFollowing(user.getFollowing());
        vo.setFollowers(user.getFollowers());
        vo.setWorks(user.getWorks());
        vo.setAvatarText(user.getAvatarText());
        vo.setRole(user.getRole());
        vo.setEmail(user.getEmail());
        vo.setNotificationEnabled(user.getNotificationEnabled());
        return vo;
    }
}
