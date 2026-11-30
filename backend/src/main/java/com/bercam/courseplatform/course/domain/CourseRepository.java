package com.bercam.courseplatform.course.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findByActiveTrueOrderByCreatedAtDesc();

    @Query("SELECT c FROM Course c JOIN FETCH c.telegramSource WHERE c.active = true ORDER BY c.updatedAt DESC")
    List<Course> findActiveCoursesOrdered();

    Optional<Course> findByTelegramSourceId(Long telegramSourceId);

    @Query("SELECT c FROM Course c WHERE c.telegramSource.chatId = :chatId AND c.active = true")
    Optional<Course> findActiveByChatId(Long chatId);

    @Query("SELECT c FROM Course c JOIN FETCH c.telegramSource WHERE c.telegramSource.chatId = :chatId")
    Optional<Course> findAnyByChatId(Long chatId);

    @Query("SELECT c FROM Course c JOIN FETCH c.telegramSource WHERE c.id = :id")
    Optional<Course> findByIdWithSource(Long id);

    boolean existsByTelegramSourceId(Long telegramSourceId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Course c WHERE c.telegramSource.chatId = :chatId AND c.active = true")
    boolean existsActiveByChatId(Long chatId);
}
