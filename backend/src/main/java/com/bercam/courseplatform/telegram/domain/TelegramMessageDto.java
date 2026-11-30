package com.bercam.courseplatform.telegram.domain;

import java.time.Instant;

public record TelegramMessageDto(
        Long messageId,
        Long chatId,
        String title,
        String caption,
        int durationSeconds,
        int width,
        int height,
        long sizeBytes,
        String mimeType,
        Long fileId,
        Instant messageDate
) {}
