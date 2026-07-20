package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.User;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface UserMapper {
    User findById(@Param("id") Long id);

    User findByAccount(@Param("account") String account);

    int insert(User user);

    List<User> search(@Param("currentUserId") Long currentUserId,
                      @Param("keyword") String keyword,
                      @Param("role") String role,
                      @Param("offset") int offset,
                      @Param("limit") int limit);

    long countSearch(@Param("currentUserId") Long currentUserId,
                     @Param("keyword") String keyword,
                     @Param("role") String role);
}
