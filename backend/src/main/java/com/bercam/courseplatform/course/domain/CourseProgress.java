package com.bercam.courseplatform.course.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "course_progress", uniqueConstraints = {
        @UniqueConstraint(name = "uk_course_progress_course", columnNames = "course_id")
})
public class CourseProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false, unique = true, foreignKey = @ForeignKey(name = "fk_course_progress_course"))
    private Course course;

    @Column(name = "last_lesson_id")
    private Long lastLessonId;

    @NotNull
    @Column(name = "completed_lessons", nullable = false)
    private Integer completedLessons = 0;

    @NotNull
    @Column(name = "progress_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal progressPercentage = BigDecimal.ZERO;

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public CourseProgress() {}

    public CourseProgress(Course course) {
        this.course = course;
        this.completedLessons = 0;
        this.progressPercentage = BigDecimal.ZERO;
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

    public Long getLastLessonId() { return lastLessonId; }
    public void setLastLessonId(Long lastLessonId) { this.lastLessonId = lastLessonId; }

    public Integer getCompletedLessons() { return completedLessons; }
    public void setCompletedLessons(Integer completedLessons) { this.completedLessons = completedLessons; }

    public BigDecimal getProgressPercentage() { return progressPercentage; }
    public void setProgressPercentage(BigDecimal progressPercentage) { this.progressPercentage = progressPercentage; }

    public Instant getUpdatedAt() { return updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CourseProgress that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
