package com.bercam.courseplatform.sync.application;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgress;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.sync.domain.ParsedSyllabus;
import com.bercam.courseplatform.sync.domain.SyllabusModule;
import com.bercam.courseplatform.sync.domain.SyllabusTopic;
import com.bercam.courseplatform.sync.domain.SyncStatusDto;
import com.bercam.courseplatform.telegram.domain.SyncStatus;
import com.bercam.courseplatform.telegram.domain.TelegramMessageDto;
import com.bercam.courseplatform.telegram.domain.TelegramSource;
import com.bercam.courseplatform.telegram.domain.TelegramSourceRepository;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

@Service
public class SyncService {

    private static final Logger logger = LoggerFactory.getLogger(SyncService.class);

    private final CourseRepository courseRepository;
    private final TelegramSourceRepository telegramSourceRepository;
    private final LessonRepository lessonRepository;
    private final CourseProgressRepository courseProgressRepository;
    private final TelegramClientPort telegramClient;
    private final SyllabusParser syllabusParser;

    private final Map<Long, SyncStatusDto> inMemoryStatus = new ConcurrentHashMap<>();
    private final Set<Long> activeSyncingCourses = ConcurrentHashMap.newKeySet();
    private final Semaphore syncThrottle = new Semaphore(2);

    public SyncService(CourseRepository courseRepository,
                       TelegramSourceRepository telegramSourceRepository,
                       LessonRepository lessonRepository,
                       CourseProgressRepository courseProgressRepository,
                       TelegramClientPort telegramClient,
                       SyllabusParser syllabusParser) {
        this.courseRepository = courseRepository;
        this.telegramSourceRepository = telegramSourceRepository;
        this.lessonRepository = lessonRepository;
        this.courseProgressRepository = courseProgressRepository;
        this.telegramClient = telegramClient;
        this.syllabusParser = syllabusParser;
    }

    public SyncStatusDto getSyncStatus(Long courseId) {
        SyncStatusDto memory = inMemoryStatus.get(courseId);
        if (memory != null) {
            return memory;
        }

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));

        TelegramSource source = course.getTelegramSource();
        int lessonCount = lessonRepository.countByCourseId(courseId);
        return new SyncStatusDto(source.getSyncStatus(), 0, lessonCount, source.getLastSyncedAt(), null);
    }

    @Async
    public void startAsyncSync(Long courseId) {
        executeSync(courseId);
    }

    // Regra SDD: I/O de rede TDLib fora de transação JPA
    public SyncStatusDto executeSync(Long courseId) {
        if (!activeSyncingCourses.add(courseId)) {
            logger.info("Sincronização já em andamento para o curso ID: {}. Ignorando disparo duplicado.", courseId);
            return getSyncStatus(courseId);
        }

        try {
            syncThrottle.acquire();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            activeSyncingCourses.remove(courseId);
            return getSyncStatus(courseId);
        }

        logger.info("Iniciando sincronização completa para o curso ID: {} (buscando todos os vídeos sem limite)", courseId);

        TelegramSource source = markSyncing(courseId);
        inMemoryStatus.put(courseId, new SyncStatusDto(SyncStatus.SYNCING, 0, 0, null, null));

        int messagesScanned = 0;
        int lessonsImported = 0;

        try {
            long fromMessageId = source.getLastSyncedMessageId() != null ? source.getLastSyncedMessageId() : 0L;
            long latestMessageId = fromMessageId;

            // fetchChatHistory já pagina internamente via SearchChatMessages paginado.
            // Uma única chamada retorna todos os vídeos do canal (sem limite de 50 ou 500).
            List<TelegramMessageDto> allMessages = telegramClient.fetchChatHistory(source.getChatId(), fromMessageId, 0);

            messagesScanned = allMessages.size();
            logger.info("Sync do curso {}: {} mensagens de vídeo encontradas via TDLib", courseId, messagesScanned);

            if (!allMessages.isEmpty()) {
                // Persiste tudo em um único lote
                BatchResult result = persistBatch(courseId, allMessages, latestMessageId);
                lessonsImported = result.lessonsImported();
                latestMessageId = result.latestMessageId();
            }

            SyncStatusDto finalStatus = completeSync(courseId, latestMessageId, messagesScanned, lessonsImported);
            inMemoryStatus.put(courseId, finalStatus);
            logger.info("Sincronização concluída com sucesso para curso {}: {} msgs lidas, {} aulas importadas",
                    courseId, messagesScanned, lessonsImported);
            return finalStatus;

        } catch (Exception e) {
            logger.error("Falha na sincronização do curso {}:", courseId, e);
            markFailed(courseId);
            SyncStatusDto errorStatus = new SyncStatusDto(SyncStatus.FAILED, messagesScanned, lessonsImported, null, e.getMessage());
            inMemoryStatus.put(courseId, errorStatus);
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Falha na importação do histórico: " + e.getMessage(), e);
        } finally {
            syncThrottle.release();
            activeSyncingCourses.remove(courseId);
        }
    }

    @Transactional
    public TelegramSource markSyncing(Long courseId) {
        Course course = courseRepository.findByIdWithSource(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));
        TelegramSource source = course.getTelegramSource();
        source.setSyncStatus(SyncStatus.SYNCING);
        telegramSourceRepository.save(source);
        return source;
    }

    @Transactional
    public BatchResult persistBatch(Long courseId, List<TelegramMessageDto> batch, long currentLatestMessageId) {
        Course course = courseRepository.findByIdWithSource(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));

        List<TelegramMessageDto> sortedBatch = new ArrayList<>(batch);
        sortedBatch.sort(Comparator.comparing(TelegramMessageDto::messageDate));

        int currentMaxPosition = lessonRepository.findMaxPositionByCourseId(courseId).orElse(0);
        int newLessons = 0;
        long latestMessageId = currentLatestMessageId;

        for (TelegramMessageDto msg : sortedBatch) {
            if (msg.messageId() > latestMessageId) {
                latestMessageId = msg.messageId();
            }

            Lesson lesson = lessonRepository.findByCourseIdAndTelegramMessageId(courseId, msg.messageId())
                    .orElseGet(() -> {
                        Lesson newLesson = new Lesson();
                        newLesson.setCourse(course);
                        newLesson.setTelegramMessageId(msg.messageId());
                        return newLesson;
                    });

            if (lesson.getId() == null) {
                currentMaxPosition++;
                lesson.setPosition(currentMaxPosition);
                newLessons++;
            }

            lesson.setTitle(msg.title());
            lesson.setDescription(msg.caption());
            lesson.setDurationSeconds(msg.durationSeconds());
            lesson.setTelegramFileId(msg.fileId());
            lesson.setMediaStatus(MediaStatus.REMOTE);
            lesson.setMessageDate(msg.messageDate());

            lessonRepository.save(lesson);
        }

        return new BatchResult(newLessons, latestMessageId);
    }

    @Transactional
    public SyncStatusDto completeSync(Long courseId, long latestMessageId, int messagesScanned, int lessonsImported) {
        Course course = courseRepository.findByIdWithSource(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));

        TelegramSource source = course.getTelegramSource();
        source.setSyncStatus(SyncStatus.COMPLETED);
        source.setLastSyncedMessageId(latestMessageId);
        source.setLastSyncedAt(Instant.now());
        telegramSourceRepository.save(source);

        reindexLessonsChronologically(courseId);
        applySyllabusIfExists(courseId, source.getChatId());
        healCourseMetadata(course);
        updateCourseProgressMetrics(course);
        return new SyncStatusDto(SyncStatus.COMPLETED, messagesScanned, lessonsImported, source.getLastSyncedAt(), null);
    }

    private void healCourseMetadata(Course course) {
        try {
            Long chatId = course.getTelegramSource().getChatId();
            if (course.getTitle() != null && course.getTitle().startsWith("Curso Telegram ")) {
                var chat = telegramClient.getChat(chatId);
                if (chat != null && chat.title() != null && !chat.title().isBlank()) {
                    course.setTitle(chat.title());
                    course.setDescription("Curso importado do canal " + chat.title());
                    course.getTelegramSource().setChatTitle(chat.title());
                    telegramSourceRepository.save(course.getTelegramSource());
                    courseRepository.save(course);
                    logger.info("Metadados do curso {} atualizados com título real: {}", course.getId(), chat.title());
                }
            }
            if (course.getCoverPath() == null || course.getCoverPath().isBlank()) {
                String photoPath = telegramClient.fetchChatPhoto(chatId);
                if (photoPath != null && !photoPath.isBlank()) {
                    course.setCoverPath(photoPath);
                    courseRepository.save(course);
                    logger.info("Foto de capa associada ao curso {}: {}", course.getId(), photoPath);
                }
            }
        } catch (Exception e) {
            logger.debug("Tentativa de cura de metadados para curso {} ignorada: {}", course.getId(), e.getMessage());
        }
    }

    private void reindexLessonsChronologically(Long courseId) {
        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByMessageDateAsc(courseId);
        int pos = 1;
        for (Lesson lesson : lessons) {
            lesson.setPosition(pos++);
            // Se tiver hashtag na descrição ou título, extrai preventivamente
            extractHashtagFromLesson(lesson);
            lessonRepository.save(lesson);
        }
        logger.info("Reindexadas {} aulas cronologicamente (mais antigo ao mais recente) para o curso {}", lessons.size(), courseId);
    }

    private void extractHashtagFromLesson(Lesson lesson) {
        if (lesson.getHashtag() != null && !lesson.getHashtag().isBlank()) {
            return;
        }
        String combined = (lesson.getTitle() != null ? lesson.getTitle() : "") + " " +
                (lesson.getDescription() != null ? lesson.getDescription() : "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("#([A-Za-z0-9_-]+)").matcher(combined);
        if (m.find()) {
            lesson.setHashtag(m.group(0).trim().toUpperCase());
        }
    }

    private void applySyllabusIfExists(Long courseId, long chatId) {
        try {
            String syllabusText = telegramClient.fetchSyllabusText(chatId);
            if (syllabusText == null || syllabusText.isBlank()) {
                logger.info("Nenhum sumário estruturado encontrado para chat {}. Aplicando inferência inteligente por títulos...", chatId);
                inferSyllabusFromLessonTitles(courseId);
                return;
            }

            ParsedSyllabus parsed = syllabusParser.parse(syllabusText);
            if (parsed.isEmpty()) {
                logger.info("Sumário vazio para chat {}. Aplicando inferência inteligente por títulos...", chatId);
                inferSyllabusFromLessonTitles(courseId);
                return;
            }

            List<Lesson> lessons = lessonRepository.findByCourseIdOrderByMessageDateAsc(courseId);
            Map<String, Lesson> lessonsByHashtag = new HashMap<>();
            for (Lesson lesson : lessons) {
                if (lesson.getHashtag() != null) {
                    lessonsByHashtag.put(lesson.getHashtag().toUpperCase(), lesson);
                }
            }

            int positionCounter = 1;
            Set<Long> processedLessonIds = new HashSet<>();

            for (SyllabusModule module : parsed.modules()) {
                for (SyllabusTopic topic : module.topics()) {
                    for (String tag : topic.hashtags()) {
                        Lesson matched = lessonsByHashtag.get(tag.toUpperCase());
                        if (matched != null) {
                            matched.setModuleTitle(module.moduleTitle());
                            matched.setTopicTitle(topic.topicTitle());
                            matched.setPosition(positionCounter++);
                            lessonRepository.save(matched);
                            processedLessonIds.add(matched.getId());
                        }
                    }
                }
            }

            // As aulas que não constavam nas hashtags do sumário continuam no final na ordem cronológica
            for (Lesson lesson : lessons) {
                if (!processedLessonIds.contains(lesson.getId())) {
                    lesson.setPosition(positionCounter++);
                    lessonRepository.save(lesson);
                }
            }

            logger.info("Sumário aplicado com sucesso para curso {}: {} aulas organizadas em tópicos",
                    courseId, processedLessonIds.size());

        } catch (Exception e) {
            logger.warn("Erro ao aplicar sumário estruturado para curso {}: {}", courseId, e.getMessage());
            inferSyllabusFromLessonTitles(courseId);
        }
    }

    private void inferSyllabusFromLessonTitles(Long courseId) {
        try {
            List<Lesson> lessons = lessonRepository.findByCourseIdOrderByMessageDateAsc(courseId);
            if (lessons.isEmpty()) return;

            java.util.regex.Pattern bracketPattern = java.util.regex.Pattern.compile("^\\[(.*?)\\]\\s*(.*)$");
            java.util.regex.Pattern dashPattern = java.util.regex.Pattern.compile("^([0-9]+\\s*[-.:]\\s*[^-\n]+?)\\s*[-–—]\\s*(.+)$");
            java.util.regex.Pattern moduleWordPattern = java.util.regex.Pattern.compile("^(M[oó]dulo\\s+[0-9A-Za-z]+|Cap[ií]tulo\\s+[0-9]+|Parte\\s+[0-9]+)\\s*[-.:]?\\s*(.*)$", java.util.regex.Pattern.CASE_INSENSITIVE);

            int inferredCount = 0;
            for (Lesson lesson : lessons) {
                if (lesson.getModuleTitle() != null && !lesson.getModuleTitle().isBlank()) {
                    continue;
                }
                String title = lesson.getTitle();
                if (title == null || title.isBlank()) continue;

                var m1 = bracketPattern.matcher(title);
                if (m1.find()) {
                    lesson.setModuleTitle(m1.group(1).trim());
                    lesson.setTopicTitle("Aulas");
                    if (!m1.group(2).isBlank()) lesson.setTitle(m1.group(2).trim());
                    lessonRepository.save(lesson);
                    inferredCount++;
                    continue;
                }

                var m2 = moduleWordPattern.matcher(title);
                if (m2.find()) {
                    lesson.setModuleTitle(m2.group(1).trim());
                    lesson.setTopicTitle("Aulas");
                    if (!m2.group(2).isBlank()) lesson.setTitle(m2.group(2).trim());
                    lessonRepository.save(lesson);
                    inferredCount++;
                    continue;
                }

                var m3 = dashPattern.matcher(title);
                if (m3.find()) {
                    lesson.setModuleTitle(m3.group(1).trim());
                    lesson.setTopicTitle("Aulas");
                    if (!m3.group(2).isBlank()) lesson.setTitle(m3.group(2).trim());
                    lessonRepository.save(lesson);
                    inferredCount++;
                }
            }
            if (inferredCount > 0) {
                logger.info("Inferência de módulos aplicada com sucesso para {} aulas do curso {}", inferredCount, courseId);
            }
        } catch (Exception e) {
            logger.debug("Erro não impeditivo na inferência de títulos para curso {}: {}", courseId, e.getMessage());
        }
    }

    @Transactional
    public void markFailed(Long courseId) {
        courseRepository.findByIdWithSource(courseId).ifPresent(course -> {
            TelegramSource source = course.getTelegramSource();
            source.setSyncStatus(SyncStatus.FAILED);
            telegramSourceRepository.save(source);
        });
    }

    private void updateCourseProgressMetrics(Course course) {
        int totalLessons = lessonRepository.countByCourseId(course.getId());
        CourseProgress cp = courseProgressRepository.findByCourseId(course.getId())
                .orElseGet(() -> new CourseProgress(course));

        if (totalLessons > 0 && cp.getCompletedLessons() > 0) {
            BigDecimal percent = BigDecimal.valueOf(cp.getCompletedLessons())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalLessons), 2, RoundingMode.HALF_UP);
            cp.setProgressPercentage(percent);
        } else {
            cp.setProgressPercentage(BigDecimal.ZERO);
        }
        courseProgressRepository.save(cp);
    }

    public record BatchResult(int lessonsImported, long latestMessageId) {}
}
