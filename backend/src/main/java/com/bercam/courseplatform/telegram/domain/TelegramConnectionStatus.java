package com.bercam.courseplatform.telegram.domain;

public enum TelegramConnectionStatus {
    NOT_AUTHENTICATED,
    WAITING_PHONE,
    WAITING_CODE,
    WAITING_PASSWORD,
    READY,
    ERROR
}
