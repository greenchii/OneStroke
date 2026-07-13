package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.entity.User;
import org.apache.ibatis.annotations.Param;

public interface UserMapper {
    User findById(@Param("id") Long id);

    User findByAccount(@Param("account") String account);

    int insert(User user);
}
