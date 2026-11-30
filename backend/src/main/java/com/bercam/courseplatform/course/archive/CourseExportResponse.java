package com.bercam.courseplatform.course.archive;

public record CourseExportResponse(
        String jobId,
        String status,
        String structure,
        int completedLessons,
        int totalLessons,
        String errorMessage,
        String downloadUrl
) {
}
