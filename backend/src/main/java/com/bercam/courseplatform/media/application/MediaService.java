package com.bercam.courseplatform.media.application;

import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.media.api.MediaStatusResponse;
import com.bercam.courseplatform.media.domain.DownloadStatus;
import com.bercam.courseplatform.media.domain.MediaAsset;
import com.bercam.courseplatform.media.domain.MediaAssetRepository;
import com.bercam.courseplatform.media.domain.port.MediaStorage;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Paths;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MediaService {

    private static final Logger logger = LoggerFactory.getLogger(MediaService.class);

    private final LessonRepository lessonRepository;
    private final MediaAssetRepository mediaAssetRepository;
    private final MediaStorage mediaStorage;
    private final TelegramClientPort telegramClientPort;

    private final ConcurrentHashMap<Long, CompletableFuture<Void>> activeDownloads = new ConcurrentHashMap<>();

    public MediaService(
            LessonRepository lessonRepository,
            MediaAssetRepository mediaAssetRepository,
            MediaStorage mediaStorage,
            TelegramClientPort telegramClientPort
    ) {
        this.lessonRepository = lessonRepository;
        this.mediaAssetRepository = mediaAssetRepository;
        this.mediaStorage = mediaStorage;
        this.telegramClientPort = telegramClientPort;
    }

    @Transactional(readOnly = true)
    public MediaStatusResponse getMediaStatus(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Aula não encontrada: " + lessonId));

        Optional<MediaAsset> assetOpt = mediaAssetRepository.findByLessonId(lessonId);

        if (lesson.getMediaStatus() == MediaStatus.READY && assetOpt.isPresent()) {
            MediaAsset asset = assetOpt.get();
            if (mediaStorage.exists(asset.getStorageKey())) {
                return new MediaStatusResponse(
                        lesson.getId(),
                        MediaStatus.READY.name(),
                        "/api/v1/lessons/" + lessonId + "/stream",
                        asset.getMimeType() != null ? asset.getMimeType() : "video/mp4",
                        asset.getSizeBytes(),
                        lesson.getDurationSeconds(),
                        null
                );
            }
        }

        return new MediaStatusResponse(
                lesson.getId(),
                lesson.getMediaStatus().name(),
                null,
                assetOpt.map(MediaAsset::getMimeType).orElse("video/mp4"),
                assetOpt.map(MediaAsset::getSizeBytes).orElse(0L),
                lesson.getDurationSeconds(),
                lesson.getMediaStatus() == MediaStatus.FAILED ? "Falha no download da mídia" : null
        );
    }

    @Transactional
    public MediaStatusResponse requestDownload(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Aula não encontrada: " + lessonId));

        if (lesson.getMediaStatus() == MediaStatus.READY) {
            return getMediaStatus(lessonId);
        }

        // Status persistido pode ter ficado órfão após reinício ou falha anterior.
        // Só suprimimos uma nova solicitação quando há trabalho ativo neste processo.
        if ((lesson.getMediaStatus() == MediaStatus.DOWNLOADING || lesson.getMediaStatus() == MediaStatus.QUEUED)
                && activeDownloads.containsKey(lessonId)) {
            return getMediaStatus(lessonId);
        }

        Long messageId = lesson.getTelegramMessageId() != null ? lesson.getTelegramMessageId() : 0L;
        Long fileId = lesson.getTelegramFileId() != null ? lesson.getTelegramFileId() : 0L;
        if (fileId == 0L && messageId == 0L) {
            throw new AppException(ErrorCode.INVALID_OPERATION, "Esta aula não possui identificador de arquivo ou mensagem Telegram válido");
        }

        Long chatId = lesson.getCourse() != null && lesson.getCourse().getTelegramSource() != null
                ? lesson.getCourse().getTelegramSource().getChatId() : 0L;
        Long courseId = lesson.getCourse() != null ? lesson.getCourse().getId() : null;
        if (courseId == null) {
            throw new AppException(ErrorCode.INVALID_OPERATION, "Aula não está associada a um curso");
        }

        // A sessão aberta resolve as relações lazy antes de iniciar o trabalho assíncrono.
        lesson.setMediaStatus(MediaStatus.QUEUED);
        lessonRepository.save(lesson);

        // A chamada TDLib e a cópia do arquivo ocorrem em outra thread, fora desta transação.
        triggerDownloadProcess(lessonId, courseId, chatId, messageId, fileId);

        return getMediaStatus(lessonId);
    }

    public Optional<CompletableFuture<Void>> getActiveDownload(Long lessonId) {
        return Optional.ofNullable(activeDownloads.get(lessonId));
    }

    private void triggerDownloadProcess(Long lessonId, Long courseId, Long chatId, Long messageId, Long telegramFileId) {
        // Execução assíncrona para não bloquear as threads HTTP do servidor web
        CompletableFuture<Void> downloadTask = CompletableFuture.runAsync(() -> {
            try {
                logger.info("Iniciando download da mídia da aula {} (chatId: {}, messageId: {}, Telegram fileId: {})...",
                        lessonId, chatId, messageId, telegramFileId);
                updateLessonStatus(lessonId, MediaStatus.DOWNLOADING);

                long effectiveChatId = chatId != null ? chatId : 0L;
                long effectiveMessageId = messageId != null ? messageId : 0L;
                int fallbackFileId = telegramFileId != null ? telegramFileId.intValue() : 0;

                String downloadedPath = telegramClientPort.downloadMessageFile(effectiveChatId, effectiveMessageId, fallbackFileId)
                        .get(); // Aguarda conclusão do download no TDLib com reidratação de arquivo

                logger.info("Arquivo baixado pela TDLib em: {}. Movendo para MediaStorage...", downloadedPath);
                String storageKey = "courses/" + courseId + "/lesson-" + lessonId + ".mp4";
                mediaStorage.storeAtomic(storageKey, Paths.get(downloadedPath));

                long sizeBytes = mediaStorage.size(storageKey);
                finalizeMediaReady(lessonId, storageKey, sizeBytes, "video/mp4");

                logger.info("Mídia da aula {} pronta para streaming com sucesso!", lessonId);
            } catch (Exception e) {
                logger.error("Erro durante o download da mídia da aula {}:", lessonId, e);
                updateLessonStatus(lessonId, MediaStatus.FAILED);
            } finally {
                activeDownloads.remove(lessonId);
            }
        });
        activeDownloads.put(lessonId, downloadTask);
    }

    // Limite padrão de cache de 5 GB para vídeos reproduzidos sob demanda
    private static final long MAX_CACHE_SIZE_BYTES = 5L * 1024 * 1024 * 1024L; // 5 GB
    private static final long TARGET_CACHE_AFTER_EVICTION = 4L * 1024 * 1024 * 1024L; // 4 GB (respiro pós-limpeza)

    @Transactional
    public void recoverMissingMedia(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Aula não encontrada: " + lessonId));

        mediaAssetRepository.findByLessonId(lessonId).ifPresent(mediaAssetRepository::delete);
        lesson.setMediaStatus(MediaStatus.REMOTE);
        lessonRepository.save(lesson);
        logger.warn("Arquivo local da aula {} ausente; mídia rebaixada para REMOTE para recuperação via Telegram", lessonId);
    }
    @Transactional
    public void touchMediaAccess(Long lessonId) {
        mediaAssetRepository.findByLessonId(lessonId).ifPresent(asset -> {
            asset.setLastAccessedAt(java.time.Instant.now());
            mediaAssetRepository.save(asset);
        });
    }

    @Transactional
    public void setOfflineStatus(Long lessonId, boolean offline) {
        mediaAssetRepository.findByLessonId(lessonId).ifPresent(asset -> {
            asset.setIsOffline(offline);
            mediaAssetRepository.save(asset);
            logger.info("Aula {} marcada com status offline = {}", lessonId, offline);
        });
    }

    @Transactional
    public void evictIfExceedsCacheLimit() {
        Long currentCache = mediaAssetRepository.getTotalCacheSizeBytes();
        if (currentCache != null && currentCache > MAX_CACHE_SIZE_BYTES) {
            logger.info("Cache de vídeos excedeu 5 GB (atual: {} bytes). Iniciando limpeza LRU do mais antigo...", currentCache);
            java.util.List<MediaAsset> candidates = mediaAssetRepository.findCacheEvictionCandidates();
            long freed = 0;

            for (MediaAsset asset : candidates) {
                if (currentCache - freed <= TARGET_CACHE_AFTER_EVICTION) {
                    break;
                }
                try {
                    mediaStorage.delete(asset.getStorageKey());
                    Lesson lesson = asset.getLesson();
                    lesson.setMediaStatus(MediaStatus.REMOTE);
                    lessonRepository.save(lesson);
                    freed += asset.getSizeBytes();
                    mediaAssetRepository.delete(asset);
                    logger.info("Vídeo evictado do cache (LRU): aula {} ({}, {} bytes)", lesson.getId(), asset.getStorageKey(), asset.getSizeBytes());
                } catch (Exception e) {
                    logger.warn("Erro ao remover arquivo de mídia no cache {}: {}", asset.getStorageKey(), e.getMessage());
                }
            }
            logger.info("Limpeza LRU concluída. Total liberado: {} bytes. Cache restante: {} bytes", freed, currentCache - freed);
        }
    }

    @Transactional
    public void updateLessonStatus(Long lessonId, MediaStatus status) {
        lessonRepository.findById(lessonId).ifPresent(l -> {
            l.setMediaStatus(status);
            lessonRepository.save(l);
        });
    }

    @Transactional
    public void finalizeMediaReady(Long lessonId, String storageKey, long sizeBytes, String mimeType) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Aula não encontrada: " + lessonId));

        MediaAsset asset = mediaAssetRepository.findByLessonId(lessonId)
                .orElseGet(() -> new MediaAsset(lesson, storageKey, mimeType, sizeBytes));

        asset.setStorageKey(storageKey);
        asset.setMimeType(mimeType);
        asset.setSizeBytes(sizeBytes);
        asset.setDownloadStatus(DownloadStatus.READY);
        asset.setLastAccessedAt(java.time.Instant.now());
        mediaAssetRepository.save(asset);

        lesson.setMediaStatus(MediaStatus.READY);
        lessonRepository.save(lesson);

        // Executa evicção automática se o cache passar do limite de 5 GB
        evictIfExceedsCacheLimit();
    }
}
