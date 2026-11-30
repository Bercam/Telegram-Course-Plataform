package com.bercam.courseplatform.sync.domain;

import com.bercam.courseplatform.telegram.domain.SyncStatus;
import java.time.Instant;

public record SyncStatusDto(
        SyncStatus status,
        int messagesScanned,
        int lessonsImported,
        Instant lastSyncedAt,
        String error
) {}
