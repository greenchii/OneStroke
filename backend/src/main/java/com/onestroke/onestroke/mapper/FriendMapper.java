package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.FriendRequest;
import com.onestroke.onestroke.vo.FriendRequestVo;
import com.onestroke.onestroke.vo.FriendVo;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface FriendMapper {
    List<Long> lockUsersForUpdate(@Param("firstUserId") Long firstUserId,
                                  @Param("secondUserId") Long secondUserId);
    boolean areFriends(@Param("userId") Long userId, @Param("friendUserId") Long friendUserId);
    FriendRequest findRequestById(@Param("id") Long id);
    FriendRequest findRequestByIdForUpdate(@Param("id") Long id);
    FriendRequest findPendingBetween(@Param("userA") Long userA, @Param("userB") Long userB);
    int insertRequest(FriendRequest request);
    int transitionRequest(@Param("id") Long id, @Param("recipientId") Long recipientId,
                          @Param("fromStatus") String fromStatus, @Param("toStatus") String toStatus);
    void insertFriendship(@Param("userId") Long userId, @Param("friendUserId") Long friendUserId);
    void deleteFriendship(@Param("userId") Long userId, @Param("friendUserId") Long friendUserId);
    List<FriendVo> listFriends(@Param("userId") Long userId);
    List<FriendRequestVo> listRequests(@Param("userId") Long userId, @Param("type") String type,
                                       @Param("status") String status, @Param("offset") int offset,
                                       @Param("limit") int limit);
    long countRequests(@Param("userId") Long userId, @Param("type") String type,
                       @Param("status") String status);
}
