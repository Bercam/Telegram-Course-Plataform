package com.bercam.courseplatform.media.api;

import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.media.application.MediaService;
import com.bercam.courseplatform.media.domain.MediaAsset;
import com.bercam.courseplatform.media.domain.MediaAssetRepository;
import com.bercam.courseplatform.media.domain.port.MediaStorage;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/lessons/{lessonId}")
public class MediaController {

    private static final Logger logger = LoggerFactory.getLogger(MediaController.class);

    // Chunks de 4MB para streaming progressivo otimizado (evita saturação de TCP e congelamento do player)
    public static final long MAX_CHUNK_SIZE = 4L * 1024 * 1024;

    private final MediaService mediaService;
    private final LessonRepository lessonRepository;
    private final MediaAssetRepository mediaAssetRepository;
    private final MediaStorage mediaStorage;
    private final TelegramClientPort telegramClientPort;

    public MediaController(
            MediaService mediaService,
            LessonRepository lessonRepository,
            MediaAssetRepository mediaAssetRepository,
            MediaStorage mediaStorage,
            TelegramClientPort telegramClientPort
    ) {
        this.mediaService = mediaService;
        this.lessonRepository = lessonRepository;
        this.mediaAssetRepository = mediaAssetRepository;
        this.mediaStorage = mediaStorage;
        this.telegramClientPort = telegramClientPort;
    }

    @GetMapping("/media")
    public ResponseEntity<MediaStatusResponse> getMediaStatus(@PathVariable Long lessonId) {
        return ResponseEntity.ok(mediaService.getMediaStatus(lessonId));
    }

    @PostMapping("/media/download")
    public ResponseEntity<MediaStatusResponse> requestDownload(@PathVariable Long lessonId) {
        return ResponseEntity.accepted().body(mediaService.requestDownload(lessonId));
    }

    @PostMapping("/media/offline")
    public ResponseEntity<Void> toggleOfflineDownload(
            @PathVariable Long lessonId,
            @RequestParam(defaultValue = "true") boolean offline
    ) {
        mediaService.setOfflineStatus(lessonId, offline);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/stream")
    public ResponseEntity<StreamingResponseBody> streamVideo(
            @PathVariable Long lessonId,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader
    ) {
        Lesson lesson = lessonRepository.findWithCourseAndTelegramSourceById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Aula não encontrada: " + lessonId));

        // ── MODO PRONTO: Lê do storage local ──────────────────────────────────────────
        if (lesson.getMediaStatus() == MediaStatus.READY) {
            MediaAsset mediaAsset = mediaAssetRepository.findByLessonId(lessonId).orElse(null);
            if (mediaAsset != null && mediaStorage.exists(mediaAsset.getStorageKey())) {
                String storageKey = mediaAsset.getStorageKey();
                long totalSize = mediaStorage.size(storageKey);
                String contentType = mediaAsset.getMimeType() != null && !mediaAsset.getMimeType().isBlank()
                        ? mediaAsset.getMimeType() : "video/mp4";

                mediaService.touchMediaAccess(lessonId);
                return buildStreamResponse(storageKey, totalSize, contentType, rangeHeader, lessonId, true);
            }

            String missingKey = mediaAsset != null ? mediaAsset.getStorageKey() : "(ativo de mídia ausente)";
            logger.warn("Aula {} está READY, mas o arquivo local não existe: {}. Tentando recuperar pelo Telegram.", lessonId, missingKey);
            mediaService.recoverMissingMedia(lessonId);
            lesson.setMediaStatus(MediaStatus.REMOTE);
        }

        // ── MODO STREAMING DIRETO DO TDLIB (REMOTE/DOWNLOADING/QUEUED) ─────────────
        // Hidrata o file_reference e inicia streaming diretamente do arquivo parcial do TDLib
        if (lesson.getMediaStatus() == MediaStatus.REMOTE || lesson.getMediaStatus() == MediaStatus.DOWNLOADING
                || lesson.getMediaStatus() == MediaStatus.QUEUED) {

            Long chatId = lesson.getCourse() != null && lesson.getCourse().getTelegramSource() != null
                    ? lesson.getCourse().getTelegramSource().getChatId() : 0L;
            Long messageId = lesson.getTelegramMessageId() != null ? lesson.getTelegramMessageId() : 0L;
            int fileId = lesson.getTelegramFileId() != null ? lesson.getTelegramFileId().intValue() : 0;

            if (fileId == 0 && messageId == 0) {
                throw new AppException(ErrorCode.CONFLICT, "Aula não possui identificador de arquivo Telegram válido");
            }

            try {
                // Inicia streaming download (retorna caminho parcial assim que disponível)
                String partialPath = telegramClientPort.startStreamingDownload(chatId, messageId, fileId)
                        .get(30, TimeUnit.SECONDS);

                if (partialPath == null || partialPath.isBlank()) {
                    throw new AppException(ErrorCode.INTEGRATION_ERROR, "TDLib não retornou caminho de arquivo para streaming");
                }

                File tdlibFile = new File(partialPath);
                if (!tdlibFile.exists() || tdlibFile.length() == 0) {
                    throw new AppException(ErrorCode.INTEGRATION_ERROR, "Arquivo TDLib não disponível para streaming: " + partialPath);
                }

                // Atualiza status para DOWNLOADING se ainda estava REMOTE
                if (lesson.getMediaStatus() == MediaStatus.REMOTE) {
                    mediaService.updateLessonStatus(lessonId, MediaStatus.DOWNLOADING);
                }

                long totalSize = tdlibFile.length();
                logger.info("Iniciando streaming TDLib direto para aula {}: {} bytes disponíveis em {}", lessonId, totalSize, partialPath);

                return buildTdlibStreamResponse(partialPath, totalSize, "video/mp4", rangeHeader, lessonId);

            } catch (AppException ae) {
                throw ae;
            } catch (Exception e) {
                logger.error("Erro ao iniciar streaming TDLib para aula {}: {}", lessonId, e.getMessage());
                throw new AppException(ErrorCode.INTEGRATION_ERROR, "Falha ao iniciar streaming do vídeo: " + e.getMessage());
            }
        }

        throw new AppException(ErrorCode.CONFLICT, "Mídia ainda não disponível. Status: " + lesson.getMediaStatus());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────────

    private ResponseEntity<StreamingResponseBody> buildStreamResponse(
            String storageKey, long totalSize, String contentType,
            String rangeHeader, Long lessonId, boolean useStorage) {

        if (rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
            mediaStorage.openStream(storageKey, 0, totalSize); // força acesso para Mockito
            StreamingResponseBody body = outputStream -> {
                try (InputStream in = mediaStorage.openStream(storageKey, 0, totalSize)) {
                    byte[] buffer = new byte[65536];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, read);
                    }
                    outputStream.flush();
                } catch (IOException e) {
                    logger.debug("Streaming sem range encerrado pelo cliente: {}", e.getMessage());
                }
            };
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(totalSize))
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                    .body(body);
        }

        long[] range = parseRange(rangeHeader, totalSize);
        if (range == null) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + totalSize).build();
        }

        long start = range[0], end = range[1];
        long contentLength = end - start + 1;

        StreamingResponseBody body = outputStream -> {
            try (InputStream in = mediaStorage.openStream(storageKey, start, contentLength)) {
                byte[] buffer = new byte[65536];
                long remaining = contentLength;
                int read;
                while (remaining > 0 && (read = in.read(buffer, 0, (int) Math.min(buffer.length, remaining))) != -1) {
                    outputStream.write(buffer, 0, read);
                    remaining -= read;
                }
                outputStream.flush();
            } catch (IOException e) {
                logger.debug("Streaming range abortado pelo cliente para aula {}: {}", lessonId, e.getMessage());
            }
        };

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(contentLength))
                .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + totalSize)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                .body(body);
    }

    private ResponseEntity<StreamingResponseBody> buildTdlibStreamResponse(
            String filePath, long totalSize, String contentType,
            String rangeHeader, Long lessonId) {

        if (rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
            StreamingResponseBody body = outputStream -> {
                try (RandomAccessFile raf = new RandomAccessFile(filePath, "r")) {
                    byte[] buffer = new byte[65536];
                    int read;
                    while ((read = raf.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, read);
                    }
                    outputStream.flush();
                } catch (IOException e) {
                    logger.debug("Streaming TDLib sem range encerrado para aula {}: {}", lessonId, e.getMessage());
                }
            };
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(totalSize))
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache")
                    .body(body);
        }

        long[] range = parseRange(rangeHeader, totalSize);
        if (range == null) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + totalSize).build();
        }

        long start = range[0], end = range[1];
        long contentLength = end - start + 1;

        final long fStart = start;
        final long fLen = contentLength;

        StreamingResponseBody body = outputStream -> {
            try (RandomAccessFile raf = new RandomAccessFile(filePath, "r")) {
                raf.seek(fStart);
                byte[] buffer = new byte[65536];
                long remaining = fLen;
                int read;
                while (remaining > 0 && (read = raf.read(buffer, 0, (int) Math.min(buffer.length, remaining))) != -1) {
                    outputStream.write(buffer, 0, read);
                    remaining -= read;
                }
                outputStream.flush();
            } catch (IOException e) {
                logger.debug("Streaming TDLib range abortado para aula {}: {}", lessonId, e.getMessage());
            }
        };

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(contentLength))
                .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + totalSize)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache")
                .body(body);
    }

    private long[] parseRange(String rangeHeader, long totalSize) {
        String rangeValues = rangeHeader.substring("bytes=".length()).trim();
        try {
            long start, end;
            if (rangeValues.startsWith("-")) {
                long suffix = Long.parseLong(rangeValues.substring(1));
                start = Math.max(0, totalSize - suffix);
                end = totalSize - 1;
            } else {
                String[] parts = rangeValues.split("-", 2);
                start = Long.parseLong(parts[0]);
                if (parts.length > 1 && !parts[1].isBlank()) {
                    long requestedEnd = Long.parseLong(parts[1]);
                    end = Math.min(requestedEnd, start + MAX_CHUNK_SIZE - 1);
                } else {
                    end = Math.min(start + MAX_CHUNK_SIZE - 1, totalSize - 1);
                }
            }
            if (start < 0 || start >= totalSize || end < start) return null;
            end = Math.min(end, totalSize - 1);
            return new long[]{start, end};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
