package com.bercam.courseplatform.lesson.domain;

import com.bercam.courseplatform.course.domain.Course;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "lesson", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lesson_course_message", columnNames = {"course_id", "telegram_message_id"})
}, indexes = {
        @Index(name = "idx_lesson_course_position", columnList = "course_id, position"),
        @Index(name = "idx_lesson_course_message_date", columnList = "course_id, message_date"),
        @Index(name = "idx_lesson_media_status", columnList = "media_status")
})
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false, foreignKey = @ForeignKey(name = "fk_lesson_course"))
    private Course course;

    @NotNull
    @Column(name = "telegram_message_id", nullable = false)
    private Long telegramMessageId;

    @NotBlank
    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @NotNull
    @Column(name = "position", nullable = false)
    private Integer position = 0;

    @NotNull
    @Column(name = "duration_seconds", nullable = false)
    private Integer durationSeconds = 0;

    @Column(name = "telegram_file_id")
    private Long telegramFileId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "media_status", nullable = false, length = 30)
    private MediaStatus mediaStatus = MediaStatus.REMOTE;

    @Column(name = "message_date")
    private Instant messageDate;

    @Column(name = "module_title")
    private String moduleTitle;

    @Column(name = "topic_title")
    private String topicTitle;

    @Column(name = "hashtag", length = 100)
    private String hashtag;

    @NotNull
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Lesson() {}

    public Lesson(Course course, Long telegramMessageId, String title, int position, int durationSeconds) {
        this.course = course;
        this.telegramMessageId = telegramMessageId;
        this.title = title;
        this.position = position;
        this.durationSeconds = durationSeconds;
        this.mediaStatus = MediaStatus.REMOTE;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }

    public Long getTelegramMessageId() { return telegramMessageId; }
    public void setTelegramMessageId(Long telegramMessageId) { this.telegramMessageId = telegramMessageId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }

    public Integer getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Integer durationSeconds) { this.durationSeconds = durationSeconds; }

    public Long getTelegramFileId() { return telegramFileId; }
    public void setTelegramFileId(Long telegramFileId) { this.telegramFileId = telegramFileId; }

    public MediaStatus getMediaStatus() { return mediaStatus; }
    public void setMediaStatus(MediaStatus mediaStatus) { this.mediaStatus = mediaStatus; }

    public Instant getMessageDate() { return messageDate; }
    public void setMessageDate(Instant messageDate) { this.messageDate = messageDate; }

    public String getModuleTitle() { return moduleTitle; }
    public void setModuleTitle(String moduleTitle) { this.moduleTitle = moduleTitle; }

    public String getTopicTitle() { return topicTitle; }
    public void setTopicTitle(String topicTitle) { this.topicTitle = topicTitle; }

    public String getHashtag() { return hashtag; }
    public void setHashtag(String hashtag) { this.hashtag = hashtag; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Lesson lesson)) return false;
        return Objects.equals(id, lesson.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
