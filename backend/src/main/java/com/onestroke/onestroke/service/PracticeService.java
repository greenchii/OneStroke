package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.PracticeRecordRequest;
import com.onestroke.onestroke.vo.PracticeRecordVo;
import java.util.List;

public interface PracticeService {
    List<PracticeRecordVo> listRecords(Long userId);

    List<String> listTips();

    PracticeRecordVo createRecord(Long userId, PracticeRecordRequest request);

    PracticeRecordVo updateRecord(Long userId, Long id, PracticeRecordRequest request);

    void deleteRecord(Long userId, Long id);
}
