package com.bercam.courseplatform.media.api;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.media.application.MediaService;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class MediaControllerTest {

    @Mock
    private MediaService mediaService;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private MediaAssetRepository mediaAssetRepository;
    @Mock
    private MediaStorage mediaStorage;
    @Mock
    private TelegramClientPort telegramClientPort;

    @InjectMocks
    private MediaController mediaController;

    private Lesson readyLesson;
    private Lesson remoteLesson;
    private MediaAsset mediaAsset;
    private final long fileSize = 1000L;
    private final String storageKey = "courses/1/lesson-10.mp4";

    @BeforeEach
    void setUp() {
        TelegramSource source = new TelegramSource(12345L, "Test Channel", "SUPERGROUP");
        Course course = new Course(source, "Test Course", "Description");
        course.setId(1L);

        readyLesson = new Lesson(course, 100L, "Ready Lesson", 1, 300);
        readyLesson.setId(10L);
        readyLesson.setMediaStatus(MediaStatus.READY);

        remoteLesson = new Lesson(course, 101L, "Remote Lesson", 2, 300);
        remoteLesson.setId(11L);
        remoteLesson.setMediaStatus(MediaStatus.REMOTE);

        mediaAsset = new MediaAsset(readyLesson, storageKey, "video/mp4", fileSize);
    }

    @Test
    @DisplayName("Streaming sem Range deve retornar 200 OK com arquivo completo")
    void shouldReturn200WithoutRange() throws Exception {
        when(lessonRepository.findWithCourseAndTelegramSourceById(10L)).thenReturn(Optional.of(readyLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(mediaAsset));
        when(mediaStorage.exists(storageKey)).thenReturn(true);
        when(mediaStorage.size(storageKey)).thenReturn(fileSize);

        byte[] fakeData = "x".repeat(1000).getBytes(StandardCharsets.UTF_8);
        when(mediaStorage.openStream(storageKey, 0, fileSize)).thenReturn(new ByteArrayInputStream(fakeData));

        ResponseEntity<StreamingResponseBody> response = mediaController.streamVideo(10L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).isEqualTo("video/mp4");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_LENGTH)).isEqualTo("1000");
        assertThat(response.getHeaders().getFirst(HttpHeaders.ACCEPT_RANGES)).isEqualTo("bytes");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        response.getBody().writeTo(out);
        assertThat(out.size()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Streaming com Range inicial (bytes=0-499) deve retornar 206 Partial Content")
    void shouldReturn206WithRange() throws Exception {
        when(lessonRepository.findWithCourseAndTelegramSourceById(10L)).thenReturn(Optional.of(readyLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(mediaAsset));
        when(mediaStorage.exists(storageKey)).thenReturn(true);
        when(mediaStorage.size(storageKey)).thenReturn(fileSize);

        byte[] fakeData = "y".repeat(500).getBytes(StandardCharsets.UTF_8);
        when(mediaStorage.openStream(storageKey, 0, 500)).thenReturn(new ByteArrayInputStream(fakeData));

        ResponseEntity<StreamingResponseBody> response = mediaController.streamVideo(10L, "bytes=0-499");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_RANGE)).isEqualTo("bytes 0-499/1000");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_LENGTH)).isEqualTo("500");
        assertThat(response.getHeaders().getFirst(HttpHeaders.ACCEPT_RANGES)).isEqualTo("bytes");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        response.getBody().writeTo(out);
        assertThat(out.size()).isEqualTo(500);
    }

    @Test
    @DisplayName("Streaming com Range aberto (bytes=500-) deve calcular até o final")
    void shouldReturn206WithOpenRange() throws Exception {
        when(lessonRepository.findWithCourseAndTelegramSourceById(10L)).thenReturn(Optional.of(readyLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(mediaAsset));
        when(mediaStorage.exists(storageKey)).thenReturn(true);
        when(mediaStorage.size(storageKey)).thenReturn(fileSize);

        byte[] fakeData = "z".repeat(500).getBytes(StandardCharsets.UTF_8);
        lenient().when(mediaStorage.openStream(storageKey, 500, 500)).thenReturn(new ByteArrayInputStream(fakeData));

        ResponseEntity<StreamingResponseBody> response = mediaController.streamVideo(10L, "bytes=500-");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_RANGE)).isEqualTo("bytes 500-999/1000");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_LENGTH)).isEqualTo("500");
    }

    @Test
    @DisplayName("Streaming com Range inválido deve retornar 416 Range Not Satisfiable")
    void shouldReturn416WithInvalidRange() {
        when(lessonRepository.findWithCourseAndTelegramSourceById(10L)).thenReturn(Optional.of(readyLesson));
        when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(mediaAsset));
        when(mediaStorage.exists(storageKey)).thenReturn(true);
        when(mediaStorage.size(storageKey)).thenReturn(fileSize);

        ResponseEntity<StreamingResponseBody> response = mediaController.streamVideo(10L, "bytes=2000-3000");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_RANGE)).isEqualTo("bytes */1000");
    }

    @Test
    @DisplayName("Deve recuperar via TDLib quando READY aponta para arquivo local ausente")
    void shouldRecoverReadyLessonWhenLocalFileIsMissing() throws Exception {
        java.nio.file.Path tdlibPath = java.nio.file.Files.createTempFile("lesson-recovery-", ".mp4");
        try {
            java.nio.file.Files.write(tdlibPath, new byte[]{1, 2, 3});
            when(lessonRepository.findWithCourseAndTelegramSourceById(10L)).thenReturn(Optional.of(readyLesson));
            when(mediaAssetRepository.findByLessonId(10L)).thenReturn(Optional.of(mediaAsset));
            when(mediaStorage.exists(storageKey)).thenReturn(false);
            when(telegramClientPort.startStreamingDownload(12345L, 100L, 0))
                    .thenReturn(CompletableFuture.completedFuture(tdlibPath.toString()));

            ResponseEntity<StreamingResponseBody> response = mediaController.streamVideo(10L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(mediaService).recoverMissingMedia(10L);
            verify(telegramClientPort).startStreamingDownload(12345L, 100L, 0);
        } finally {
            java.nio.file.Files.deleteIfExists(tdlibPath);
        }
    }
    @Test
    @DisplayName("Streaming de aula REMOTE sem arquivo TDLib deve lançar AppException")
    void shouldThrowForRemoteLessonWhenTdlibFails() {
        when(lessonRepository.findWithCourseAndTelegramSourceById(11L)).thenReturn(Optional.of(remoteLesson));
        // TDLib retorna exceção (file not found, sem messageId ou fileId válidos)
        // remoteLesson tem telegramMessageId=101L e telegramFileId=null → fileId=0, messageId=101
        // chatId virá de course.telegramSource.chatId = 12345L
        when(telegramClientPort.startStreamingDownload(12345L, 101L, 0))
                .thenReturn(java.util.concurrent.CompletableFuture.failedFuture(
                        new RuntimeException("400: File not found")));

        assertThatThrownBy(() -> mediaController.streamVideo(11L, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTEGRATION_ERROR);
    }
}
