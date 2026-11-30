package com.bercam.courseplatform.telegram.domain;

public record TelegramConnectionDto(
        TelegramConnectionStatus status,
        String phoneNumberHint
) {}
