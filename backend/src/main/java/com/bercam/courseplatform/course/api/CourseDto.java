package com.bercam.courseplatform.course.api;

import com.bercam.courseplatform.telegram.domain.SyncStatus;
import java.math.BigDecimal;

public record CourseDto(
        Long id,
        String title,
        String description,
        String coverUrl,
        int lessonCount,
        int completedLessons,
        BigDecimal progressPercentage,
        SyncStatus syncStatus,
        ContinueLessonDto continueLesson
) {
    public record ContinueLessonDto(Long id, String title, int positionSeconds) {}
}
