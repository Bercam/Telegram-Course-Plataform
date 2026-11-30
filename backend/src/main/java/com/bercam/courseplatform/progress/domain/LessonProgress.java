package com.bercam.courseplatform.progress.domain;

import com.bercam.courseplatform.lesson.domain.Lesson;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "lesson_progress", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lesson_progress_lesson", columnNames = "lesson_id")
})
public class LessonProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false, unique = true, foreignKey = @ForeignKey(name = "fk_lesson_progress_lesson"))
    private Lesson lesson;

    @NotNull
    @Column(name = "position_seconds", nullable = false)
    private Integer positionSeconds = 0;

    @NotNull
    @Column(name = "completed", nullable = false)
    private Boolean completed = false;

    @NotNull
    @Column(name = "revision", nullable = false)
    private Long revision = 1L;

    @NotNull
    @Column(name = "last_watched_at", nullable = false)
    private Instant lastWatchedAt = Instant.now();

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public LessonProgress() {}

    public LessonProgress(Lesson lesson) {
        this.lesson = lesson;
        this.positionSeconds = 0;
        this.completed = false;
        this.revision = 0L;
        this.lastWatchedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public LessonProgress(Lesson lesson, int positionSeconds, boolean completed) {
        this.lesson = lesson;
        this.positionSeconds = positionSeconds;
        this.completed = completed;
        this.revision = 1L;
        this.lastWatchedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Lesson getLesson() { return lesson; }
    public void setLesson(Lesson lesson) { this.lesson = lesson; }

    public Integer getPositionSeconds() { return positionSeconds; }
    public void setPositionSeconds(Integer positionSeconds) { this.positionSeconds = positionSeconds; }

    public Boolean getCompleted() { return completed; }
    public void setCompleted(Boolean completed) { this.completed = completed; }

    public Long getRevision() { return revision; }
    public void setRevision(Long revision) { this.revision = revision; }

    public Instant getLastWatchedAt() { return lastWatchedAt; }
    public void setLastWatchedAt(Instant lastWatchedAt) { this.lastWatchedAt = lastWatchedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LessonProgress that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
