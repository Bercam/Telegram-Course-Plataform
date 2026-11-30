package com.bercam.courseplatform.lesson;

import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.api.LessonDetailDto;
import com.bercam.courseplatform.lesson.api.LessonListResponse;
import com.bercam.courseplatform.lesson.application.LessonService;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LessonServiceTest {

    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private LessonProgressRepository lessonProgressRepository;

    @InjectMocks
    private LessonService lessonService;

    private Course course;
    private Lesson lesson1;
    private Lesson lesson2;

    @BeforeEach
    void setUp() {
        course = new Course();
        course.setId(1L);

        lesson1 = new Lesson(course, 101L, "Aula 1", 1, 600);
        lesson1.setId(10L);

        lesson2 = new Lesson(course, 102L, "Aula 2", 2, 1200);
        lesson2.setId(20L);
    }

    @Test
    @DisplayName("Deve listar aulas ordenadas com paginação e progresso calculado")
    void shouldListLessonsWithPagingAndProgress() {
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findByCourseIdOrderByPositionAsc(1L)).thenReturn(List.of(lesson1, lesson2));

        LessonProgress lp1 = new LessonProgress(lesson1, 300, false);
        when(lessonProgressRepository.findByLessonId(10L)).thenReturn(Optional.of(lp1));
        when(lessonProgressRepository.findByLessonId(20L)).thenReturn(Optional.empty());

        LessonListResponse response = lessonService.listLessons(1L, null, 10);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).title()).isEqualTo("Aula 1");
        assertThat(response.items().get(0).progressPercentage()).isEqualTo("50.00");
        assertThat(response.items().get(0).completed()).isFalse();
        assertThat(response.items().get(1).progressPercentage()).isEqualTo("0.00");
    }

    @Test
    @DisplayName("Deve retornar todas as aulas sem corte quando size <= 0")
    void shouldReturnAllLessonsWhenSizeIsZeroOrNegative() {
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findByCourseIdOrderByPositionAsc(1L)).thenReturn(List.of(lesson1, lesson2));

        LessonListResponse response = lessonService.listLessons(1L, null, 0);

        assertThat(response.items()).hasSize(2);
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    @DisplayName("Deve lançar erro ao listar aulas de curso inexistente")
    void shouldThrowWhenCourseNotFound() {
        when(courseRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> lessonService.listLessons(99L, null, 10))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("Deve detalhar aula com sucesso")
    void shouldGetLessonDetail() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(lesson1));
        LessonProgress lp1 = new LessonProgress(lesson1, 540, true);
        when(lessonProgressRepository.findByLessonId(10L)).thenReturn(Optional.of(lp1));

        LessonDetailDto detail = lessonService.getLesson(10L);

        assertThat(detail.id()).isEqualTo(10L);
        assertThat(detail.title()).isEqualTo("Aula 1");
        assertThat(detail.completed()).isTrue();
        assertThat(detail.positionSeconds()).isEqualTo(540);
        assertThat(detail.progressPercentage()).isEqualTo("90.00");
    }

    @Test
    @DisplayName("Deve resolver próxima aula a continuar")
    void shouldResolveContinueLesson() {
        when(courseRepository.existsById(1L)).thenReturn(true);
        when(lessonRepository.findByCourseIdOrderByPositionAsc(1L)).thenReturn(List.of(lesson1, lesson2));

        // Aula 1 concluída, Aula 2 pendente
        LessonProgress lp1 = new LessonProgress(lesson1, 600, true);
        when(lessonProgressRepository.findByLessonId(10L)).thenReturn(Optional.of(lp1));
        when(lessonProgressRepository.findByLessonId(20L)).thenReturn(Optional.empty());

        Optional<CourseDto.ContinueLessonDto> cont = lessonService.getContinueLesson(1L);

        assertThat(cont).isPresent();
        assertThat(cont.get().id()).isEqualTo(20L);
        assertThat(cont.get().title()).isEqualTo("Aula 2");
    }
}
