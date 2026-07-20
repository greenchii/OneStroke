package com.onestroke.onestroke.vo;

import java.util.List;

public record ChatMessagePageVo(List<ChatMessageVo> items, Long nextBeforeId, boolean hasMore) {
}
