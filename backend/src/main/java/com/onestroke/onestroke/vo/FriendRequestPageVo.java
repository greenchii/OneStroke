package com.onestroke.onestroke.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FriendRequestPageVo {
    private List<FriendRequestVo> items;
    private long total;
    private int page;
    private int size;
}
