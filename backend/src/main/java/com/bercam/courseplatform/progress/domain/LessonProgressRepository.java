package com.bercam.courseplatform.progress.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

    Optional<LessonProgress> findByLessonId(Long lessonId);

    @Query("SELECT lp FROM LessonProgress lp JOIN lp.lesson l WHERE l.course.id = :courseId")
    List<LessonProgress> findByCourseId(Long courseId);

    @Query("SELECT COUNT(lp) FROM LessonProgress lp JOIN lp.lesson l WHERE l.course.id = :courseId AND lp.completed = true")
    int countCompletedByCourseId(Long courseId);
}
