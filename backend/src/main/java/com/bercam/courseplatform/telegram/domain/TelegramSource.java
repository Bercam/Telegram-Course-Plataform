package com.bercam.courseplatform.telegram.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "telegram_source", uniqueConstraints = {
        @UniqueConstraint(name = "uk_telegram_source_chat_id", columnNames = "chat_id")
})
public class TelegramSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(name = "chat_id", nullable = false, unique = true)
    private Long chatId;

    @NotBlank
    @Column(name = "chat_title", nullable = false)
    private String chatTitle;

    @NotBlank
    @Column(name = "chat_type", nullable = false, length = 40)
    private String chatType;

    @Column(name = "last_synced_message_id")
    private Long lastSyncedMessageId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "sync_status", nullable = false, length = 30)
    private SyncStatus syncStatus = SyncStatus.PENDING;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @NotNull
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public TelegramSource() {}

    public TelegramSource(Long chatId, String chatTitle, String chatType) {
        this.chatId = chatId;
        this.chatTitle = chatTitle;
        this.chatType = chatType;
        this.syncStatus = SyncStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getChatId() { return chatId; }
    public void setChatId(Long chatId) { this.chatId = chatId; }

    public String getChatTitle() { return chatTitle; }
    public void setChatTitle(String chatTitle) { this.chatTitle = chatTitle; }

    public String getChatType() { return chatType; }
    public void setChatType(String chatType) { this.chatType = chatType; }

    public Long getLastSyncedMessageId() { return lastSyncedMessageId; }
    public void setLastSyncedMessageId(Long lastSyncedMessageId) { this.lastSyncedMessageId = lastSyncedMessageId; }

    public SyncStatus getSyncStatus() { return syncStatus; }
    public void setSyncStatus(SyncStatus syncStatus) { this.syncStatus = syncStatus; }

    public Instant getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TelegramSource that)) return false;
        return Objects.equals(chatId, that.chatId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(chatId);
    }
}
