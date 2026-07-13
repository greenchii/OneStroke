package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.dto.CheckinRequest;
import com.onestroke.onestroke.entity.Checkin;
import com.onestroke.onestroke.mapper.CheckinMapper;
import com.onestroke.onestroke.service.CheckinService;
import com.onestroke.onestroke.vo.CheckinStatsVo;
import com.onestroke.onestroke.vo.CheckinVo;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckinServiceImpl implements CheckinService {

    private final CheckinMapper checkinMapper;

    @Override
    @Transactional(readOnly = true)
    public CheckinVo today(Long userId) {
        boolean checked = checkinMapper.findByUserIdAndDate(userId, LocalDate.now()) != null;
        return new CheckinVo(checked, continuousDays(userId));
    }

    @Override
    @Transactional
    public CheckinVo checkin(Long userId, CheckinRequest request) {
        LocalDate today = LocalDate.now();
        Checkin checkin = checkinMapper.findByUserIdAndDate(userId, today);
        if (checkin == null) {
            checkin = new Checkin();
            checkin.setUserId(userId);
            checkin.setCheckinDate(today);
            checkin.setNote(request == null ? null : request.getNote());
            checkinMapper.insert(checkin);
        }
        return new CheckinVo(true, continuousDays(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public CheckinStatsVo stats(Long userId) {
        return new CheckinStatsVo(continuousDays(userId), checkinMapper.countByUserId(userId));
    }

    private int continuousDays(Long userId) {
        Set<LocalDate> dates = new HashSet<>();
        checkinMapper.findByUserId(userId).forEach(checkin -> dates.add(checkin.getCheckinDate()));
        LocalDate cursor = LocalDate.now();
        if (!dates.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        int days = 0;
        while (dates.contains(cursor)) {
            days++;
            cursor = cursor.minusDays(1);
        }
        return days;
    }
}
