package com.bercam.courseplatform.telegram.domain;

public record TelegramChatDto(
        Long chatId,
        String title,
        String type,
        boolean isAlreadyAdded
) {}
