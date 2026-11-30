package com.bercam.courseplatform.media.domain;

import com.bercam.courseplatform.lesson.domain.Lesson;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "media_asset", uniqueConstraints = {
        @UniqueConstraint(name = "uk_media_asset_storage_key", columnNames = "storage_key"),
        @UniqueConstraint(name = "uk_media_asset_lesson", columnNames = "lesson_id")
})
public class MediaAsset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false, unique = true, foreignKey = @ForeignKey(name = "fk_media_asset_lesson"))
    private Lesson lesson;

    @NotBlank
    @Column(name = "storage_key", nullable = false, length = 500, unique = true)
    private String storageKey;

    @Column(name = "mime_type", length = 100)
    private String mimeType;

    @NotNull
    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes = 0L;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "download_status", nullable = false, length = 30)
    private DownloadStatus downloadStatus = DownloadStatus.READY;

    @NotNull
    @Column(name = "downloaded_at", nullable = false)
    private Instant downloadedAt = Instant.now();

    @NotNull
    @Column(name = "last_accessed_at", nullable = false)
    private Instant lastAccessedAt = Instant.now();

    @NotNull
    @Column(name = "is_offline", nullable = false)
    private Boolean isOffline = false;

    public MediaAsset() {}

    public MediaAsset(Lesson lesson, String storageKey, String mimeType, Long sizeBytes) {
        this.lesson = lesson;
        this.storageKey = storageKey;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.downloadStatus = DownloadStatus.READY;
        this.downloadedAt = Instant.now();
        this.lastAccessedAt = Instant.now();
        this.isOffline = false;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Lesson getLesson() { return lesson; }
    public void setLesson(Lesson lesson) { this.lesson = lesson; }

    public String getStorageKey() { return storageKey; }
    public void setStorageKey(String storageKey) { this.storageKey = storageKey; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public Long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }

    public DownloadStatus getDownloadStatus() { return downloadStatus; }
    public void setDownloadStatus(DownloadStatus downloadStatus) { this.downloadStatus = downloadStatus; }

    public Instant getDownloadedAt() { return downloadedAt; }
    public void setDownloadedAt(Instant downloadedAt) { this.downloadedAt = downloadedAt; }

    public Instant getLastAccessedAt() { return lastAccessedAt; }
    public void setLastAccessedAt(Instant lastAccessedAt) { this.lastAccessedAt = lastAccessedAt; }

    public Boolean getIsOffline() { return isOffline; }
    public void setIsOffline(Boolean isOffline) { this.isOffline = isOffline; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MediaAsset that)) return false;
        return Objects.equals(storageKey, that.storageKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(storageKey);
    }
}
