package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.WorkRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.WorkService;
import com.onestroke.onestroke.vo.WorkVo;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/works")
public class WorkController {

    private final WorkService workService;

    @GetMapping
    public ApiResponse<List<WorkVo>> listWorks() {
        return ApiResponse.ok(workService.listWorks(SecurityUtils.currentUserId()));
    }

    @PostMapping
    public ApiResponse<WorkVo> createWork(@Valid @RequestBody WorkRequest request) {
        return ApiResponse.ok(workService.createWork(SecurityUtils.currentUserId(), request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> deleteWork(@PathVariable Long id) {
        workService.deleteWork(SecurityUtils.currentUserId(), id);
        return ApiResponse.ok(Map.of("success", true, "id", id));
    }
}
