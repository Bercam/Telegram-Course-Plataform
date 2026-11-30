package com.bercam.courseplatform.lesson.api;

import com.bercam.courseplatform.lesson.domain.MediaStatus;
import java.math.BigDecimal;

public record LessonDto(
        Long id,
        String title,
        int durationSeconds,
        int position,
        MediaStatus mediaStatus,
        boolean completed,
        BigDecimal progressPercentage,
        String moduleTitle,
        String topicTitle,
        String hashtag
) {}
