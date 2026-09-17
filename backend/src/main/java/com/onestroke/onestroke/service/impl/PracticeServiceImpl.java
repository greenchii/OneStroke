package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.common.BusinessException;
import com.onestroke.onestroke.common.ErrorCode;
import com.onestroke.onestroke.dto.PracticeRecordRequest;
import com.onestroke.onestroke.mapper.PracticeEvaluationMapper;
import com.onestroke.onestroke.pojo.PracticeRecord;
import com.onestroke.onestroke.mapper.PracticeRecordMapper;
import com.onestroke.onestroke.mapper.PracticeTipMapper;
import com.onestroke.onestroke.service.PracticeService;
import com.onestroke.onestroke.vo.PracticeRecordVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PracticeServiceImpl implements PracticeService {

    private final PracticeRecordMapper practiceRecordMapper;
    private final PracticeEvaluationMapper practiceEvaluationMapper;
    private final PracticeTipMapper practiceTipMapper;

    @Override
    @Transactional(readOnly = true)
    public List<PracticeRecordVo> listRecords(Long userId) {
        return practiceRecordMapper.findByUserId(userId).stream().map(this::toVo).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listTips() {
        return practiceTipMapper.findAll().stream().map(tip -> tip.getContent()).toList();
    }

    @Override
    @Transactional
    public PracticeRecordVo createRecord(Long userId, PracticeRecordRequest request) {
        PracticeRecord record = fromRequest(userId, null, request);
        practiceRecordMapper.insert(record);
        return toVo(record);
    }

    @Override
    @Transactional
    public PracticeRecordVo updateRecord(Long userId, Long id, PracticeRecordRequest request) {
        if (practiceRecordMapper.findByIdAndUserId(id, userId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice record not found");
        }
        PracticeRecord record = fromRequest(userId, id, request);
        practiceRecordMapper.update(record);
        return toVo(record);
    }

    @Override
    @Transactional
    public void deleteRecord(Long userId, Long id) {
        practiceEvaluationMapper.deleteByPracticeIdAndUserId(id, userId);
        if (practiceRecordMapper.deleteByIdAndUserId(id, userId) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Practice record not found");
        }
    }

    private PracticeRecord fromRequest(Long userId, Long id, PracticeRecordRequest request) {
        PracticeRecord record = new PracticeRecord();
        record.setId(id);
        record.setUserId(userId);
        record.setTitle(request.getTitle());
        record.setPracticeDate(request.getDate());
        record.setCourse(request.getCourse());
        record.setImage(request.getImage());
        record.setSummary(request.getSummary());
        record.setTeacherComment(request.getTeacherComment());
        record.setTargetChar(request.getTargetChar());
        record.setTargetStyleId(request.getTargetStyleId());
        record.setReferenceId(request.getReferenceId());
        record.setCanvasWidth(request.getCanvasWidth());
        record.setCanvasHeight(request.getCanvasHeight());
        record.setStrokesJson(request.getStrokesJson());
        return record;
    }

    private PracticeRecordVo toVo(PracticeRecord record) {
        PracticeRecordVo vo = new PracticeRecordVo();
        vo.setId(record.getId());
        vo.setTitle(record.getTitle());
        vo.setDate(record.getPracticeDate());
        vo.setCourse(record.getCourse());
        vo.setImage(record.getImage());
        vo.setSummary(record.getSummary());
        vo.setTeacherComment(record.getTeacherComment());
        vo.setTargetChar(record.getTargetChar());
        vo.setTargetStyleId(record.getTargetStyleId());
        vo.setReferenceId(record.getReferenceId());
        vo.setCourseId(record.getCourseId());
        vo.setAnalysisStatus(record.getAnalysisStatus());
        vo.setAnalysisCompletedAt(record.getAnalysisCompletedAt());
        vo.setRecentScore(record.getRecentScore());
        vo.setCanvasWidth(record.getCanvasWidth());
        vo.setCanvasHeight(record.getCanvasHeight());
        vo.setStrokesJson(record.getStrokesJson());
        return vo;
    }
}
