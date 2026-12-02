package com.bercam.courseplatform.lesson.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Long> {

    @Query("SELECT l FROM Lesson l WHERE l.course.id = :courseId ORDER BY l.position ASC, l.messageDate ASC, l.telegramMessageId ASC")
    List<Lesson> findByCourseIdOrderByPositionAsc(Long courseId);

    List<Lesson> findByCourseIdOrderByMessageDateAsc(Long courseId);

    @Query("SELECT l FROM Lesson l JOIN FETCH l.course c JOIN FETCH c.telegramSource WHERE l.id = :lessonId")
    Optional<Lesson> findWithCourseAndTelegramSourceById(Long lessonId);

    Optional<Lesson> findByCourseIdAndTelegramMessageId(Long courseId, Long telegramMessageId);

    @Query("SELECT MAX(l.position) FROM Lesson l WHERE l.course.id = :courseId")
    Optional<Integer> findMaxPositionByCourseId(Long courseId);

    int countByCourseId(Long courseId);

    boolean existsByCourseIdAndTelegramMessageId(Long courseId, Long telegramMessageId);
}
