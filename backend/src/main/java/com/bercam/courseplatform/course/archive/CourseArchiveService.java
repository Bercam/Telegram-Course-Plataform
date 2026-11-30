package com.bercam.courseplatform.course.archive;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.media.domain.MediaAsset;
import com.bercam.courseplatform.media.domain.MediaAssetRepository;
import com.bercam.courseplatform.media.domain.port.MediaStorage;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class CourseArchiveService {
    private static final Duration JOB_TTL = Duration.ofHours(1);
    private static final long TELEGRAM_FILE_TIMEOUT_MINUTES = 60;

    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final MediaAssetRepository mediaAssetRepository;
    private final MediaStorage mediaStorage;
    private final TelegramClientPort telegramClient;
    private final Map<UUID, ExportJob> jobs = new ConcurrentHashMap<>();
    private final Path exportDirectory = Path.of(System.getProperty("java.io.tmpdir"), "telegram-course-platform-exports");
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(2), task -> {
                Thread thread = new Thread(task, "course-archive-export");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public CourseArchiveService(CourseRepository courseRepository, LessonRepository lessonRepository,
                                MediaAssetRepository mediaAssetRepository, MediaStorage mediaStorage,
                                TelegramClientPort telegramClient) {
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.mediaAssetRepository = mediaAssetRepository;
        this.mediaStorage = mediaStorage;
        this.telegramClient = telegramClient;
    }

    @PostConstruct
    void initializeExportDirectory() {
        try {
            Files.createDirectories(exportDirectory);
            try (var files = Files.list(exportDirectory)) {
                files.filter(file -> file.getFileName().toString().startsWith("course-export-")
                                && file.getFileName().toString().endsWith(".zip"))
                        .forEach(file -> {
                            try { Files.deleteIfExists(file); } catch (Exception ignored) { }
                        });
            }
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Não foi possível preparar o diretório temporário de exportações.", ex);
        }
    }
    @Transactional(readOnly = true)
    public CourseExportResponse startExport(Long courseId, String requestedStructure) {
        Structure structure;
        try {
            structure = Structure.valueOf(requestedStructure == null ? "" : requestedStructure);
        } catch (IllegalArgumentException ex) {
            throw new AppException(ErrorCode.INVALID_REQUEST, "Escolha uma estrutura de exportação válida.");
        }
        cleanupExpiredJobs();

        Course course = courseRepository.findByIdWithSource(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));
        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByPositionAsc(courseId);
        Map<Long, String> localKeys = new HashMap<>();
        for (MediaAsset asset : mediaAssetRepository.findByLessonCourseId(courseId)) {
            localKeys.put(asset.getLesson().getId(), asset.getStorageKey());
        }

        List<LessonSnapshot> snapshot = new ArrayList<>(lessons.size());
        for (Lesson lesson : lessons) {
            snapshot.add(new LessonSnapshot(lesson.getId(), lesson.getTelegramMessageId(), lesson.getTelegramFileId(),
                    lesson.getPosition(), lesson.getTitle(), lesson.getModuleTitle(), lesson.getTopicTitle(),
                    localKeys.get(lesson.getId())));
        }
        long chatId = course.getTelegramSource().getChatId();
        ExportJob job = new ExportJob(UUID.randomUUID(), course.getTitle(), structure, snapshot.size());
        jobs.put(job.id, job);
        try {
            executor.execute(() -> buildArchive(job, chatId, snapshot));
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            jobs.remove(job.id);
            throw new AppException(ErrorCode.CONFLICT, "Já há exportações em andamento. Tente novamente em alguns instantes.");
        }
        return toResponse(job);
    }

    public CourseExportResponse getStatus(UUID jobId) {
        cleanupExpiredJobs();
        return toResponse(findJob(jobId));
    }

    public Path getCompletedArchive(UUID jobId) {
        cleanupExpiredJobs();
        ExportJob job = findJob(jobId);
        if (!"COMPLETED".equals(job.status) || job.archivePath == null || !Files.isRegularFile(job.archivePath)) {
            throw new AppException(ErrorCode.CONFLICT, "O arquivo ZIP ainda não está pronto.");
        }
        return job.archivePath;
    }

    public String getDownloadFilename(UUID jobId) {
        return safeSegment(findJob(jobId).courseTitle) + ".zip";
    }

    private void buildArchive(ExportJob job, long chatId, List<LessonSnapshot> lessons) {
        Path archive = null;
        try {
            archive = Files.createTempFile(exportDirectory, "course-export-" + job.id + "-", ".zip");
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                zip.setLevel(Deflater.BEST_SPEED);
                int index = 0;
                for (LessonSnapshot lesson : lessons) {
                    index++;
                    Path downloaded = null;
                    InputStream media = null;
                    try {
                        if (lesson.storageKey != null && mediaStorage.exists(lesson.storageKey)) {
                            media = mediaStorage.openStream(lesson.storageKey, 0, mediaStorage.size(lesson.storageKey));
                        } else {
                            int fileId = lesson.telegramFileId == null ? 0 : Math.toIntExact(lesson.telegramFileId);
                            String path = telegramClient.downloadMessageFile(chatId, lesson.messageId, fileId)
                                    .get(TELEGRAM_FILE_TIMEOUT_MINUTES, TimeUnit.MINUTES);
                            if (path == null || path.isBlank()) {
                                throw new IllegalStateException("Telegram não disponibilizou o arquivo da aula " + index);
                            }
                            downloaded = Path.of(path);
                            media = Files.newInputStream(downloaded);
                        }
                        String entryName = entryName(job.structure, lesson, index, downloaded);
                        zip.putNextEntry(new ZipEntry(entryName));
                        media.transferTo(zip);
                        zip.closeEntry();
                    } finally {
                        if (media != null) media.close();
                    }
                    job.completedLessons = index;
                }
            }
            job.archivePath = archive;
            job.status = "COMPLETED";
        } catch (Exception ex) {
            job.errorMessage = "Não foi possível exportar o curso: " + safeError(ex);
            job.status = "FAILED";
            if (archive != null) {
                try { Files.deleteIfExists(archive); } catch (Exception ignored) { }
            }
        }
    }

    private String entryName(Structure structure, LessonSnapshot lesson, int index, Path downloaded) {
        String title = safeSegment(lesson.title == null ? "Aula" : lesson.title);
        String extension = extension(downloaded);
        String numbered = String.format(Locale.ROOT, "%03d - %s%s", index, title, extension);
        if (structure == Structure.NUMBERED) return numbered;
        String module = safeSegment(lesson.moduleTitle == null || lesson.moduleTitle.isBlank() ? "Sem módulo" : lesson.moduleTitle);
        String topic = safeSegment(lesson.topicTitle == null || lesson.topicTitle.isBlank() ? "Sem tópico" : lesson.topicTitle);
        return module + "/" + topic + "/" + numbered;
    }

    private String extension(Path downloaded) {
        if (downloaded != null && downloaded.getFileName() != null) {
            String name = downloaded.getFileName().toString();
            int dot = name.lastIndexOf('.');
            if (dot >= 0 && dot < name.length() - 1 && name.length() - dot <= 10) {
                return name.substring(dot).replaceAll("[^a-zA-Z0-9.]", "");
            }
        }
        return ".mp4";
    }

    private String safeSegment(String value) {
        if (value == null || value.isBlank()) return "Curso";
        String cleaned = value.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        while (cleaned.endsWith(".") || cleaned.endsWith(" ")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        if (cleaned.isBlank() || cleaned.equals(".") || cleaned.equals("..")) return "Sem título";
        return cleaned.length() > 120 ? cleaned.substring(0, 120).trim() : cleaned;
    }

    private String safeError(Exception ex) {
        Throwable cause = ex;
        while (cause.getCause() != null) cause = cause.getCause();
        String message = cause.getMessage();
        if (message == null || message.isBlank()) return cause.getClass().getSimpleName();
        return message.length() > 240 ? message.substring(0, 240) : message;
    }

    private ExportJob findJob(UUID jobId) {
        ExportJob job = jobs.get(jobId);
        if (job == null) throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Exportação não encontrada ou expirada.");
        return job;
    }

    private CourseExportResponse toResponse(ExportJob job) {
        String url = "COMPLETED".equals(job.status) ? "/api/v1/courses/exports/" + job.id + "/download" : null;
        return new CourseExportResponse(job.id.toString(), job.status, job.structure.name(),
                job.completedLessons, job.totalLessons, job.errorMessage, url);
    }

    private void cleanupExpiredJobs() {
        Instant cutoff = Instant.now().minus(JOB_TTL);
        jobs.values().removeIf(job -> {
            if (job.finishedAt != null && job.finishedAt.isBefore(cutoff)) {
                if (job.archivePath != null) {
                    try { Files.deleteIfExists(job.archivePath); } catch (Exception ignored) { }
                }
                return true;
            }
            return false;
        });
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
        jobs.values().forEach(job -> {
            if (job.archivePath != null) {
                try { Files.deleteIfExists(job.archivePath); } catch (Exception ignored) { }
            }
        });
    }

    private enum Structure { NUMBERED, TOPIC_FOLDERS }
    private record LessonSnapshot(Long id, Long messageId, Long telegramFileId, Integer position,
                                  String title, String moduleTitle, String topicTitle, String storageKey) { }

    private static final class ExportJob {
        private final UUID id;
        private final String courseTitle;
        private final Structure structure;
        private final int totalLessons;
        private volatile Instant finishedAt;
        private volatile int completedLessons;
        private volatile String status = "RUNNING";
        private volatile String errorMessage;
        private volatile Path archivePath;

        private ExportJob(UUID id, String courseTitle, Structure structure, int totalLessons) {
            this.id = id;
            this.courseTitle = courseTitle;
            this.structure = structure;
            this.totalLessons = totalLessons;
        }
    }
}
