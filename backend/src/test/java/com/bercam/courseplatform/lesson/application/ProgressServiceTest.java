package com.bercam.courseplatform.lesson.application;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgress;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProgressServiceTest {

    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private LessonProgressRepository progressRepository;
    @Mock
    private CourseProgressRepository courseProgressRepository;

    @InjectMocks
    private ProgressService progressService;

    private Course course;
    private Lesson lesson;
    private LessonProgress progress;

    @BeforeEach
    void setUp() {
        course = new Course();
        course.setId(1L);

        lesson = new Lesson();
        lesson.setId(10L);
        lesson.setCourse(course);
        lesson.setDurationSeconds(1000);
        progress = new LessonProgress(lesson);
    }

    @Test
    @DisplayName("Deve retornar progresso existente ou criar novo quando não há registro")
    void getProgressCreatesWhenMissing() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson));
        when(progressRepository.findByLessonId(10L)).thenReturn(Optional.empty());

        LessonProgress result = progressService.getProgress(10L);
        assertThat(result.getLesson()).isEqualTo(lesson);
        assertThat(result.getPositionSeconds()).isZero();
    }

    @Test
    @DisplayName("Salvar progresso valida posição e aceita revisão maior")
    void saveProgressValidAndHigherRevision() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson));
        lenient().when(progressRepository.findByLessonId(10L)).thenReturn(Optional.of(progress));
        when(progressRepository.save(any(LessonProgress.class))).thenAnswer(i -> i.getArgument(0));

        LessonProgress saved = progressService.saveProgress(10L, 500, 2L);
        assertThat(saved.getPositionSeconds()).isEqualTo(500);
        assertThat(saved.getRevision()).isEqualTo(2L);
        assertThat(saved.getCompleted()).isFalse();
    }

    @Test
    @DisplayName("Salvar progresso ignora revisão menor ou igual")
    void saveProgressIgnoresOldRevision() {
        progress.setRevision(5L);
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson));
        lenient().when(progressRepository.findByLessonId(10L)).thenReturn(Optional.of(progress));

        LessonProgress saved = progressService.saveProgress(10L, 600, 3L);
        assertThat(saved.getRevision()).isEqualTo(5L);
        assertThat(saved.getPositionSeconds()).isEqualTo(0);
    }

    @Test
    @DisplayName("Salvar progresso marca como concluído quando atinge 90%")
    void saveProgressMarksCompleted() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson));
        lenient().when(progressRepository.findByLessonId(10L)).thenReturn(Optional.of(progress));
        when(progressRepository.save(any(LessonProgress.class))).thenAnswer(i -> i.getArgument(0));

        LessonProgress saved = progressService.saveProgress(10L, 950, 1L);
        assertThat(saved.getCompleted()).isTrue();
    }

    @Test
    @DisplayName("Salvar progresso lança erro para posição fora do intervalo")
    void saveProgressInvalidPosition() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson));
        lenient().when(progressRepository.findByLessonId(10L)).thenReturn(Optional.of(progress));

        assertThatThrownBy(() -> progressService.saveProgress(10L, -10, 1L))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }
}
