package com.bercam.courseplatform.media.api;

public record MediaStatusResponse(
        Long lessonId,
        String status,
        String streamUrl,
        String mimeType,
        Long sizeBytes,
        Integer durationSeconds,
        String errorMessage
) {}
