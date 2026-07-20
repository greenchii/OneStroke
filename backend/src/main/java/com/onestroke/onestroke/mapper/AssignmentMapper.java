package com.onestroke.onestroke.mapper;

import com.onestroke.onestroke.pojo.Assignment;
import com.onestroke.onestroke.pojo.AssignmentSubmission;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface AssignmentMapper {
    List<Assignment> findAll();

    Assignment findById(@Param("id") Long id);

    AssignmentSubmission findSubmission(@Param("assignmentId") Long assignmentId, @Param("userId") Long userId);

    AssignmentSubmission findSubmissionByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    int insertSubmission(AssignmentSubmission submission);

    int updateSubmission(AssignmentSubmission submission);
}
