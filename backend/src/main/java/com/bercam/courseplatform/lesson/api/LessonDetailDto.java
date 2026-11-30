package com.bercam.courseplatform.lesson.api;

import com.bercam.courseplatform.lesson.domain.MediaStatus;
import java.math.BigDecimal;

public record LessonDetailDto(
        Long id,
        Long courseId,
        Long telegramMessageId,
        String title,
        String description,
        int position,
        int durationSeconds,
        MediaStatus mediaStatus,
        boolean completed,
        BigDecimal progressPercentage,
        int positionSeconds,
        String moduleTitle,
        String topicTitle,
        String hashtag
) {}
