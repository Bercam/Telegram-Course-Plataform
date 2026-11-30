package com.bercam.courseplatform.course;

import com.bercam.courseplatform.course.api.AddCourseRequest;
import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.course.application.CourseService;
import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.sync.application.SyncService;
import com.bercam.courseplatform.telegram.domain.SyncStatus;
import com.bercam.courseplatform.telegram.domain.TelegramChatDto;
import com.bercam.courseplatform.telegram.domain.TelegramSource;
import com.bercam.courseplatform.telegram.domain.TelegramSourceRepository;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private TelegramSourceRepository telegramSourceRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private LessonProgressRepository lessonProgressRepository;
    @Mock
    private CourseProgressRepository courseProgressRepository;
    @Mock
    private TelegramClientPort telegramClient;
    @Mock
    private SyncService syncService;

    @InjectMocks
    private CourseService courseService;

    private TelegramSource sampleSource;
    private Course sampleCourse;

    @BeforeEach
    void setup() {
        sampleSource = new TelegramSource(123456789L, "Java Pro", "supergroup");
        sampleSource.setId(1L);

        sampleCourse = new Course(sampleSource, "Java Pro", "Desc");
        sampleCourse.setId(10L);
    }

    @Test
    @DisplayName("Deve adicionar curso novo com sucesso e iniciar sincronização assíncrona")
    void shouldAddCourseSuccessfully() {
        when(telegramClient.getChat(123456789L)).thenReturn(new TelegramChatDto(123456789L, "Java Pro", "SUPERGROUP", false));
        when(telegramSourceRepository.findByChatId(123456789L)).thenReturn(Optional.empty());
        when(telegramSourceRepository.save(any(TelegramSource.class))).thenReturn(sampleSource);
        when(courseRepository.save(any(Course.class))).thenReturn(sampleCourse);

        CourseDto dto = courseService.addCourse(new AddCourseRequest(123456789L));

        assertThat(dto).isNotNull();
        assertThat(dto.id()).isEqualTo(10L);
        assertThat(dto.title()).isEqualTo("Java Pro");
        assertThat(dto.syncStatus()).isEqualTo(SyncStatus.PENDING);

        verify(syncService, times(1)).startAsyncSync(10L);
    }

    @Test
    @DisplayName("Deve impedir adição de curso duplicado com mesmo chatId e lançar DUPLICATE_RESOURCE (409)")
    void shouldPreventDuplicateCourseAddition() {
        // O addCourse primeiro chama telegramClient.getChat() que pode lançar exceção (não conectado),
        // depois chama persistNewCourse que usa existsActiveByChatId
        when(telegramClient.getChat(123456789L)).thenReturn(new TelegramChatDto(123456789L, "Java Pro", "SUPERGROUP", false));
        when(courseRepository.existsActiveByChatId(123456789L)).thenReturn(true);

        assertThatThrownBy(() -> courseService.addCourse(new AddCourseRequest(123456789L)))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.DUPLICATE_RESOURCE);

        verify(courseRepository, never()).save(any());
        verify(syncService, never()).startAsyncSync(any());
    }

    @Test
    @DisplayName("Deve desativar curso com remoção lógica")
    void shouldDeleteCourseLogically() {
        when(courseRepository.findById(10L)).thenReturn(Optional.of(sampleCourse));

        courseService.deleteCourse(10L);

        assertThat(sampleCourse.getActive()).isFalse();
        verify(courseRepository, times(1)).save(sampleCourse);
    }
}
