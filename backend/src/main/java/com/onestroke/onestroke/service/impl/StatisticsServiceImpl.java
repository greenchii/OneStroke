package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.mapper.CheckinMapper;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.service.StatisticsService;
import com.onestroke.onestroke.vo.OverviewVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private final CheckinMapper checkinMapper;
    private final PracticeRecordMapper practiceRecordMapper;

    @Override
    @Transactional(readOnly = true)
    public OverviewVo overview(Long userId) {
        int checkinDays = checkinMapper.countByUserId(userId);
        int finished = practiceRecordMapper.findByUserId(userId).size();
        return new OverviewVo(checkinDays, 126, 3, finished, 780, 1000);
    }
}
