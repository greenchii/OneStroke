package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.CheckinRequest;
import com.onestroke.onestroke.vo.CheckinStatsVo;
import com.onestroke.onestroke.vo.CheckinVo;

public interface CheckinService {
    CheckinVo today(Long userId);

    CheckinVo checkin(Long userId, CheckinRequest request);

    CheckinStatsVo stats(Long userId);
}
