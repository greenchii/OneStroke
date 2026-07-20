package com.onestroke.onestroke.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FriendAcceptVo {
    private String status;
    private FriendVo friend;
    private Long conversationId;
}
