package com.bercam.courseplatform.sync;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgress;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.sync.application.SyncService;
import com.bercam.courseplatform.sync.domain.SyncStatusDto;
import com.bercam.courseplatform.telegram.domain.SyncStatus;
import com.bercam.courseplatform.telegram.domain.TelegramMessageDto;
import com.bercam.courseplatform.telegram.domain.TelegramSource;
import com.bercam.courseplatform.telegram.domain.TelegramSourceRepository;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private TelegramSourceRepository telegramSourceRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private CourseProgressRepository courseProgressRepository;
    @Mock
    private TelegramClientPort telegramClient;
    @Mock
    private com.bercam.courseplatform.sync.application.SyllabusParser syllabusParser;

    @InjectMocks
    private SyncService syncService;

    @Test
    @DisplayName("Deve importar páginas do histórico com upsert idempotente e atualizar status para COMPLETED")
    void shouldImportHistoryIdempotently() {
        TelegramSource source = new TelegramSource(555L, "Spring Boot", "supergroup");
        source.setId(1L);

        Course course = new Course(source, "Spring Boot Curso", "Desc");
        course.setId(20L);

        when(courseRepository.findByIdWithSource(20L)).thenReturn(Optional.of(course));

        TelegramMessageDto msg1 = new TelegramMessageDto(
                101L, 555L, "Aula 1", "Introdução", 600, 1920, 1080, 50000000L, "video/mp4", 9001L, Instant.now().minusSeconds(3600));
        TelegramMessageDto msg2 = new TelegramMessageDto(
                102L, 555L, "Aula 2", "Configuração", 1200, 1920, 1080, 80000000L, "video/mp4", 9002L, Instant.now().minusSeconds(1800));

        when(telegramClient.fetchChatHistory(555L, 0L, 0)).thenReturn(List.of(msg1, msg2));
        when(lessonRepository.findMaxPositionByCourseId(20L)).thenReturn(Optional.of(0));
        when(lessonRepository.findByCourseIdAndTelegramMessageId(20L, 101L)).thenReturn(Optional.empty());
        when(lessonRepository.findByCourseIdAndTelegramMessageId(20L, 102L)).thenReturn(Optional.empty());
        when(courseProgressRepository.findByCourseId(20L)).thenReturn(Optional.of(new CourseProgress(course)));

        SyncStatusDto status = syncService.executeSync(20L);

        assertThat(status.status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(status.messagesScanned()).isEqualTo(2);
        assertThat(status.lessonsImported()).isEqualTo(2);

        // Verifica que foram salvas 2 aulas
        verify(lessonRepository, times(2)).save(any(Lesson.class));
        assertThat(source.getSyncStatus()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(source.getLastSyncedMessageId()).isEqualTo(102L);
    }

    @Test
    @DisplayName("Não deve duplicar aulas se a mesma mensagem já foi importada previamente")
    void shouldNotDuplicateExistingLesson() {
        TelegramSource source = new TelegramSource(777L, "Angular", "channel");
        source.setId(2L);
        Course course = new Course(source, "Angular Curso", "Desc");
        course.setId(30L);

        when(courseRepository.findByIdWithSource(30L)).thenReturn(Optional.of(course));

        TelegramMessageDto msg = new TelegramMessageDto(
                201L, 777L, "Aula 1 Atualizada", "Novo Caption", 900, 1920, 1080, 60000000L, "video/mp4", 9003L, Instant.now());

        when(telegramClient.fetchChatHistory(777L, 0L, 0)).thenReturn(List.of(msg));

        // A aula já existe
        Lesson existing = new Lesson(course, 201L, "Aula 1 Antiga", 1, 900);
        existing.setId(500L);
        when(lessonRepository.findByCourseIdAndTelegramMessageId(30L, 201L)).thenReturn(Optional.of(existing));
        when(courseProgressRepository.findByCourseId(30L)).thenReturn(Optional.of(new CourseProgress(course)));

        SyncStatusDto status = syncService.executeSync(30L);

        assertThat(status.status()).isEqualTo(SyncStatus.COMPLETED);
        assertThat(status.lessonsImported()).isEqualTo(0); // Não foi nova aula, apenas atualização
        assertThat(existing.getTitle()).isEqualTo("Aula 1 Atualizada"); // Título atualizado
        verify(lessonRepository, times(1)).save(existing);
    }
}
