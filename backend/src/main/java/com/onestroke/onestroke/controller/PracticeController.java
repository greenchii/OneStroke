package com.onestroke.onestroke.controller;

import com.onestroke.onestroke.common.ApiResponse;
import com.onestroke.onestroke.dto.PracticeRecordRequest;
import com.onestroke.onestroke.security.SecurityUtils;
import com.onestroke.onestroke.service.PracticeService;
import com.onestroke.onestroke.vo.PracticeRecordVo;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/practice")
public class PracticeController {

    private final PracticeService practiceService;

    @GetMapping("/records")
    public ApiResponse<List<PracticeRecordVo>> listRecords() {
        return ApiResponse.ok(practiceService.listRecords(SecurityUtils.currentUserId()));
    }

    @PostMapping("/records")
    public ApiResponse<PracticeRecordVo> createRecord(@Valid @RequestBody PracticeRecordRequest request) {
        return ApiResponse.ok(practiceService.createRecord(SecurityUtils.currentUserId(), request));
    }

    @PutMapping("/records/{id}")
    public ApiResponse<PracticeRecordVo> updateRecord(@PathVariable Long id, @Valid @RequestBody PracticeRecordRequest request) {
        return ApiResponse.ok(practiceService.updateRecord(SecurityUtils.currentUserId(), id, request));
    }

    @DeleteMapping("/records/{id}")
    public ApiResponse<Map<String, Object>> deleteRecord(@PathVariable Long id) {
        practiceService.deleteRecord(SecurityUtils.currentUserId(), id);
        return ApiResponse.ok(Map.of("success", true, "id", id));
    }

    @GetMapping("/tips")
    public ApiResponse<List<String>> listTips() {
        return ApiResponse.ok(practiceService.listTips());
    }
}
