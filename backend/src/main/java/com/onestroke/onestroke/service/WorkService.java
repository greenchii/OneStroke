package com.onestroke.onestroke.service;

import com.onestroke.onestroke.dto.WorkRequest;
import com.onestroke.onestroke.vo.WorkVo;
import java.util.List;

public interface WorkService {
    List<WorkVo> listWorks(Long userId);

    WorkVo createWork(Long userId, WorkRequest request);

    void deleteWork(Long userId, Long id);
}
