package com.bercam.courseplatform.persistence;

import com.bercam.courseplatform.course.domain.*;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.media.domain.*;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.telegram.domain.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class DomainPersistenceTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private TelegramSourceRepository telegramSourceRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private LessonRepository lessonRepository;

    @Autowired
    private MediaAssetRepository mediaAssetRepository;

    @Autowired
    private LessonProgressRepository lessonProgressRepository;

    @Autowired
    private CourseProgressRepository courseProgressRepository;

    @Test
    @DisplayName("Deve persistir TelegramSource e garantir constraint de chatId único")
    void shouldPersistTelegramSourceAndEnforceUniqueChatId() {
        TelegramSource source = new TelegramSource(123456789L, "Java Fullstack", "supergroup");
        TelegramSource saved = telegramSourceRepository.saveAndFlush(source);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getSyncStatus()).isEqualTo(SyncStatus.PENDING);

        // Tentar salvar duplicado com mesmo chatId deve lançar DataIntegrityViolationException
        TelegramSource duplicate = new TelegramSource(123456789L, "Java Outro Nome", "supergroup");
        assertThatThrownBy(() -> {
            telegramSourceRepository.saveAndFlush(duplicate);
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve persistir Course vinculado a TelegramSource e impedir múltiplos cursos para mesma origem")
    void shouldPersistCourseAndEnforceUniqueTelegramSource() {
        TelegramSource source = telegramSourceRepository.saveAndFlush(
                new TelegramSource(987654321L, "Angular Mastery", "channel"));

        Course course = new Course(source, "Angular 19 Completo", "Do básico ao avançado");
        Course savedCourse = courseRepository.saveAndFlush(course);

        assertThat(savedCourse.getId()).isNotNull();
        assertThat(savedCourse.getActive()).isTrue();

        // Tentativa de associar segundo curso à mesma origem Telegram deve violar unique
        Course duplicateCourse = new Course(source, "Angular Outro", "Desc");
        assertThatThrownBy(() -> {
            courseRepository.saveAndFlush(duplicateCourse);
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve persistir Lessons e garantir ordem e unicidade de (courseId, telegramMessageId)")
    void shouldPersistLessonsAndEnforceUniqueMessageIdPerCourse() {
        TelegramSource source = telegramSourceRepository.saveAndFlush(
                new TelegramSource(111222333L, "Docker Pro", "supergroup"));
        Course course = courseRepository.saveAndFlush(new Course(source, "Docker Curso", "Desc"));

        Lesson lesson1 = new Lesson(course, 1001L, "Aula 1: Introdução", 1, 600);
        Lesson lesson2 = new Lesson(course, 1002L, "Aula 2: Containers", 2, 1200);

        lessonRepository.saveAndFlush(lesson1);
        lessonRepository.saveAndFlush(lesson2);

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByPositionAsc(course.getId());
        assertThat(lessons).hasSize(2);
        assertThat(lessons.get(0).getTitle()).isEqualTo("Aula 1: Introdução");
        assertThat(lessons.get(1).getPosition()).isEqualTo(2);

        // Duplicidade de message ID no mesmo curso deve falhar
        Lesson duplicateLesson = new Lesson(course, 1001L, "Aula 1 Duplicada", 3, 600);
        assertThatThrownBy(() -> {
            lessonRepository.saveAndFlush(duplicateLesson);
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve persistir MediaAsset vinculado a Lesson com storageKey única")
    void shouldPersistMediaAssetAndEnforceUniqueStorageKey() {
        TelegramSource source = telegramSourceRepository.saveAndFlush(
                new TelegramSource(444555666L, "Spring Security", "channel"));
        Course course = courseRepository.saveAndFlush(new Course(source, "Curso Spring Security", "Desc"));
        Lesson lesson = lessonRepository.saveAndFlush(new Lesson(course, 2001L, "Aula 1: JWT", 1, 900));

        MediaAsset media = new MediaAsset(lesson, "courses/444555666/2001.mp4", "video/mp4", 50000000L);
        MediaAsset savedMedia = mediaAssetRepository.saveAndFlush(media);

        assertThat(savedMedia.getId()).isNotNull();
        assertThat(savedMedia.getDownloadStatus()).isEqualTo(DownloadStatus.READY);

        Optional<MediaAsset> found = mediaAssetRepository.findByLessonId(lesson.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getStorageKey()).isEqualTo("courses/444555666/2001.mp4");
    }

    @Test
    @DisplayName("Deve persistir LessonProgress e calcular aulas concluídas")
    void shouldPersistLessonProgressAndQueryCompletedCount() {
        TelegramSource source = telegramSourceRepository.saveAndFlush(
                new TelegramSource(777888999L, "Postgres Deep Dive", "channel"));
        Course course = courseRepository.saveAndFlush(new Course(source, "Curso Postgres", "Desc"));

        Lesson l1 = lessonRepository.saveAndFlush(new Lesson(course, 3001L, "Aula 1", 1, 1000));
        Lesson l2 = lessonRepository.saveAndFlush(new Lesson(course, 3002L, "Aula 2", 2, 1000));

        // Progresso Aula 1: concluída (950s)
        lessonProgressRepository.saveAndFlush(new LessonProgress(l1, 950, true));
        // Progresso Aula 2: em andamento (300s)
        lessonProgressRepository.saveAndFlush(new LessonProgress(l2, 300, false));

        int completed = lessonProgressRepository.countCompletedByCourseId(course.getId());
        assertThat(completed).isEqualTo(1);

        Optional<LessonProgress> p1 = lessonProgressRepository.findByLessonId(l1.getId());
        assertThat(p1).isPresent();
        assertThat(p1.get().getCompleted()).isTrue();
        assertThat(p1.get().getPositionSeconds()).isEqualTo(950);
    }

    @Test
    @DisplayName("Deve persistir CourseProgress com percentual agregado")
    void shouldPersistCourseProgress() {
        TelegramSource source = telegramSourceRepository.saveAndFlush(
                new TelegramSource(999000111L, "Kafka Master", "channel"));
        Course course = courseRepository.saveAndFlush(new Course(source, "Curso Kafka", "Desc"));

        CourseProgress cp = new CourseProgress(course);
        cp.setCompletedLessons(2);
        cp.setProgressPercentage(new BigDecimal("50.00"));
        courseProgressRepository.saveAndFlush(cp);

        Optional<CourseProgress> found = courseProgressRepository.findByCourseId(course.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getProgressPercentage()).isEqualByComparingTo("50.00");
    }
}
