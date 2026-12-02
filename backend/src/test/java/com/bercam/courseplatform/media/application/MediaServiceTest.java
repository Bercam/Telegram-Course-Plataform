package com.bercam.courseplatform.media.application;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.media.api.MediaStatusResponse;
import com.bercam.courseplatform.media.domain.MediaAsset;
import com.bercam.courseplatform.media.domain.MediaAssetRepository;
import com.bercam.courseplatform.media.domain.port.MediaStorage;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.telegram.domain.TelegramSource;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MediaServiceTest {

    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private MediaAssetRepository mediaAssetRepository;
    @Mock
    private MediaStorage mediaStorage;
    @Mock
    private TelegramClientPort telegramClientPort;

    @InjectMocks
    private MediaService mediaService;

    private Lesson sampleLesson;
    private Course sampleCourse;

    @BeforeEach
    void setUp() {
        TelegramSource source = new TelegramSource(12345L, "Test Channel", "SUPERGROUP");
        sampleCourse = new Course(source, "Test Course", "Description");
        sampleCourse.setId(1L);
        sampleLesson = new Lesson(sampleCourse, 100L, "Intro Lesson", 1, 300);
        sampleLesson.setId(10L);
        sampleLesson.setTelegramFileId(999L);
    }

    @Test
    @DisplayName("Deve retornar status REMOTE para aula não baixada")
    void shouldReturnRemoteStatus() {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(sampleLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.empty());

        MediaStatusResponse status = mediaService.getMediaStatus(10L);

        assertThat(status.lessonId()).isEqualTo(10L);
        assertThat(status.status()).isEqualTo("REMOTE");
        assertThat(status.streamUrl()).isNull();
    }

    @Test
    @DisplayName("Deve retornar status READY e streamUrl para aula baixada")
    void shouldReturnReadyStatus() {
        sampleLesson.setMediaStatus(MediaStatus.READY);
        MediaAsset asset = new MediaAsset(sampleLesson, "course-1/lesson-10.mp4", "video/mp4", 1024L);

        when(lessonRepository.findById(10L)).thenReturn(Optional.of(sampleLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(asset));
        when(mediaStorage.exists("course-1/lesson-10.mp4")).thenReturn(true);

        MediaStatusResponse status = mediaService.getMediaStatus(10L);

        assertThat(status.status()).isEqualTo("READY");
        assertThat(status.streamUrl()).isEqualTo("/api/v1/lessons/10/stream");
        assertThat(status.sizeBytes()).isEqualTo(1024L);
    }

    @Test
    @DisplayName("Deve limpar o registro de mídia ausente e rebaixar a aula para REMOTE")
    void shouldRecoverMissingLocalMedia() {
        sampleLesson.setMediaStatus(MediaStatus.READY);
        MediaAsset asset = new MediaAsset(sampleLesson, "courses/1/lesson-10.mp4", "video/mp4", 1024L);
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(sampleLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(asset));

        mediaService.recoverMissingMedia(10L);

        assertThat(sampleLesson.getMediaStatus()).isEqualTo(MediaStatus.REMOTE);
        verify(mediaAssetRepository).delete(asset);
        verify(lessonRepository).save(sampleLesson);
    }
    @Test
    @DisplayName("Deve solicitar download para aula com status REMOTE")
    void shouldRequestDownloadForRemoteLesson() throws Exception {
        when(lessonRepository.findById(10L)).thenReturn(Optional.of(sampleLesson));
        when(telegramClientPort.downloadMessageFile(12345L, 100L, 999)).thenReturn(CompletableFuture.completedFuture("temp/path.mp4"));

        MediaStatusResponse response = mediaService.requestDownload(10L);

        assertThat(response).isNotNull();
        if (mediaService.getActiveDownload(10L).isPresent()) {
            mediaService.getActiveDownload(10L).get().get(5, java.util.concurrent.TimeUnit.SECONDS);
        }
        verify(lessonRepository, atLeastOnce()).save(any(Lesson.class));
    }

    @Test
    @DisplayName("Deve lançar erro ao consultar aula inexistente")
    void shouldThrowWhenLessonNotFound() {
        when(lessonRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mediaService.getMediaStatus(999L))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("Deve evictar vídeos mais antigos do cache quando limite de 5GB for ultrapassado")
    void shouldEvictOldestCachedVideosWhenExceedingLimit() {
        long overLimit = 6L * 1024 * 1024 * 1024L; // 6 GB
        when(mediaAssetRepository.getTotalCacheSizeBytes()).thenReturn(overLimit);

        MediaAsset oldAsset = new MediaAsset(sampleLesson, "course-1/lesson-10.mp4", "video/mp4", 2L * 1024 * 1024 * 1024L);
        when(mediaAssetRepository.findCacheEvictionCandidates()).thenReturn(java.util.List.of(oldAsset));

        mediaService.evictIfExceedsCacheLimit();

        verify(mediaStorage).delete("course-1/lesson-10.mp4");
        verify(mediaAssetRepository).delete(oldAsset);
        assertThat(sampleLesson.getMediaStatus()).isEqualTo(MediaStatus.REMOTE);
    }
}
