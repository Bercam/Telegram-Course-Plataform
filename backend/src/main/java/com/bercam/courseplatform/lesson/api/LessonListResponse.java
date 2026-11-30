package com.bercam.courseplatform.lesson.api;

import java.util.List;

public record LessonListResponse(
        List<LessonDto> items,
        String nextCursor
) {}
