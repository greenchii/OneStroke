package com.onestroke.onestroke.service.impl;

import com.onestroke.onestroke.dto.WorkRequest;
import com.onestroke.onestroke.pojo.Work;
import com.onestroke.onestroke.mapper.WorkMapper;
import com.onestroke.onestroke.service.WorkService;
import com.onestroke.onestroke.vo.WorkVo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WorkServiceImpl implements WorkService {

    private final WorkMapper workMapper;

    @Override
    @Transactional(readOnly = true)
    public List<WorkVo> listWorks(Long userId) {
        return workMapper.findByUserId(userId).stream().map(this::toVo).toList();
    }

    @Override
    @Transactional
    public WorkVo createWork(Long userId, WorkRequest request) {
        Work work = new Work();
        work.setUserId(userId);
        work.setTitle(request.getTitle());
        work.setImage(request.getImage());
        work.setLikes(0);
        workMapper.insert(work);
        return toVo(work);
    }

    @Override
    @Transactional
    public void deleteWork(Long userId, Long id) {
        workMapper.deleteByIdAndUserId(id, userId);
    }

    private WorkVo toVo(Work work) {
        WorkVo vo = new WorkVo();
        vo.setId(work.getId());
        vo.setTitle(work.getTitle());
        vo.setLikes(work.getLikes());
        vo.setImage(work.getImage());
        return vo;
    }
}
