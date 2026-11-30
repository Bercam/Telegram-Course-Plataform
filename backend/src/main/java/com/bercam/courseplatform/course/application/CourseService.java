package com.bercam.courseplatform.course.application;

import com.bercam.courseplatform.course.api.AddCourseRequest;
import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgress;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.sync.application.SyncService;
import com.bercam.courseplatform.telegram.domain.SyncStatus;
import com.bercam.courseplatform.telegram.domain.TelegramChatDto;
import com.bercam.courseplatform.telegram.domain.TelegramSource;
import com.bercam.courseplatform.telegram.domain.TelegramSourceRepository;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final TelegramSourceRepository telegramSourceRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final CourseProgressRepository courseProgressRepository;
    private final TelegramClientPort telegramClient;
    private final SyncService syncService;

    public CourseService(CourseRepository courseRepository,
                         TelegramSourceRepository telegramSourceRepository,
                         LessonRepository lessonRepository,
                         LessonProgressRepository lessonProgressRepository,
                         CourseProgressRepository courseProgressRepository,
                         TelegramClientPort telegramClient,
                         SyncService syncService) {
        this.courseRepository = courseRepository;
        this.telegramSourceRepository = telegramSourceRepository;
        this.lessonRepository = lessonRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.courseProgressRepository = courseProgressRepository;
        this.telegramClient = telegramClient;
        this.syncService = syncService;
    }

    public CourseDto addCourse(AddCourseRequest request) {
        Long chatId = request.telegramChatId();

        // 1. Busca metadados do chat na TDLib FORA de transação de banco (Regra da Constituição)
        String resolvedTitle = "Curso Telegram " + chatId;
        String resolvedType = "SUPERGROUP";
        String resolvedCover = null;

        try {
            // Tenta obter chat específico diretamente
            TelegramChatDto directChat = telegramClient.getChat(chatId);
            if (directChat != null && directChat.title() != null && !directChat.title().isBlank()) {
                resolvedTitle = directChat.title();
                resolvedType = directChat.type();
            } else {
                List<TelegramChatDto> chats = telegramClient.listChats(100);
                for (TelegramChatDto c : chats) {
                    if (c.chatId().equals(chatId)) {
                        if (c.title() != null && !c.title().isBlank()) {
                            resolvedTitle = c.title();
                        }
                        resolvedType = c.type();
                        break;
                    }
                }
            }
        } catch (Exception e) {
            // Continua com título fallback
        }

        try {
            resolvedCover = telegramClient.fetchChatPhoto(chatId);
        } catch (Exception e) {
            // Foto opcional
        }

        // 2. Persiste entidades em transação JPA isolada
        CourseDto created = persistNewCourse(chatId, resolvedTitle, resolvedType, resolvedCover);

        // 3. Dispara sincronização assíncrona
        syncService.startAsyncSync(created.id());

        return created;
    }

    @Transactional
    public CourseDto persistNewCourse(Long chatId, String title, String type) {
        return persistNewCourse(chatId, title, type, null);
    }

    @Transactional
    public CourseDto persistNewCourse(Long chatId, String title, String type, String coverPath) {
        // 1. Verifica se já existe um curso ATIVO para este chat → duplicata real
        if (courseRepository.existsActiveByChatId(chatId)) {
            throw new AppException(ErrorCode.DUPLICATE_RESOURCE, "O chat informado já foi adicionado como curso.");
        }

        // 2. Se o curso existia e foi deletado (soft-delete), REativa-o em vez de criar novo
        Optional<Course> existingCourseOpt = courseRepository.findAnyByChatId(chatId);
        if (existingCourseOpt.isPresent()) {
            Course course = existingCourseOpt.get();
            course.setActive(true);
            if (title != null && !title.startsWith("Curso Telegram -100") && !title.startsWith("Curso Telegram 100")) {
                course.setTitle(title);
                course.setDescription("Curso importado do canal " + title);
            }
            if (coverPath != null && !coverPath.isBlank()) {
                course.setCoverPath(coverPath);
            }
            TelegramSource source = course.getTelegramSource();
            if (title != null) {
                source.setChatTitle(title);
            }
            source.setSyncStatus(SyncStatus.PENDING);
            source.setLastSyncedMessageId(null); // força re-sync completo
            telegramSourceRepository.save(source);
            courseRepository.save(course);

            CourseProgress cp = courseProgressRepository.findByCourseId(course.getId())
                    .orElseGet(() -> courseProgressRepository.save(new CourseProgress(course)));

            return mapToDto(course, cp);
        }

        // 3. Primeira adição: cria TelegramSource e Course do zero
        Optional<TelegramSource> existingSource = telegramSourceRepository.findByChatId(chatId);
        TelegramSource source = existingSource.orElseGet(() ->
                telegramSourceRepository.save(new TelegramSource(chatId, title, type)));

        source.setSyncStatus(SyncStatus.PENDING);
        if (title != null) {
            source.setChatTitle(title);
        }
        telegramSourceRepository.save(source);

        Course course = new Course(source, title, "Curso importado do canal " + title);
        if (coverPath != null && !coverPath.isBlank()) {
            course.setCoverPath(coverPath);
        }
        Course savedCourse = courseRepository.save(course);
        if (savedCourse == null) {
            savedCourse = course;
        }

        CourseProgress cp = new CourseProgress(savedCourse);
        courseProgressRepository.save(cp);

        return mapToDto(savedCourse, cp);
    }

    @Transactional(readOnly = true)
    public List<CourseDto> listActiveCourses() {
        List<Course> courses = courseRepository.findActiveCoursesOrdered();
        List<CourseDto> result = new ArrayList<>();

        for (Course c : courses) {
            CourseProgress cp = courseProgressRepository.findByCourseId(c.getId())
                    .orElseGet(() -> new CourseProgress(c));
            result.add(mapToDto(c, cp));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public CourseDto getCourse(Long courseId) {
        Course course = courseRepository.findByIdWithSource(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));

        CourseProgress cp = courseProgressRepository.findByCourseId(courseId)
                .orElseGet(() -> new CourseProgress(course));

        return mapToDto(course, cp);
    }

    @Transactional
    public void deleteCourse(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId));

        course.setActive(false);
        courseRepository.save(course);
    }

    public java.util.Optional<java.io.File> getCourseCoverFile(Long courseId) {
        return courseRepository.findById(courseId)
                .map(Course::getCoverPath)
                .filter(p -> p != null && !p.isBlank())
                .map(java.io.File::new)
                .filter(java.io.File::exists);
    }

    private CourseDto mapToDto(Course course, CourseProgress progress) {
        int totalLessons = lessonRepository.countByCourseId(course.getId());
        int completedLessons = progress.getCompletedLessons();
        BigDecimal percentage = progress.getProgressPercentage();
        SyncStatus syncStatus = course.getTelegramSource().getSyncStatus();

        CourseDto.ContinueLessonDto continueLesson = resolveContinueLesson(course.getId());

        String coverUrl = null;
        if (course.getCoverPath() != null && !course.getCoverPath().isBlank()) {
            coverUrl = "/api/v1/courses/" + course.getId() + "/cover";
        }

        return new CourseDto(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                coverUrl,
                totalLessons,
                completedLessons,
                percentage,
                syncStatus,
                continueLesson
        );
    }

    private CourseDto.ContinueLessonDto resolveContinueLesson(Long courseId) {
        // Se o CourseProgress tem lastLessonId, dá prioridade a ele
        Optional<CourseProgress> cpOpt = courseProgressRepository.findByCourseId(courseId);
        if (cpOpt.isPresent() && cpOpt.get().getLastLessonId() != null) {
            Optional<Lesson> lastL = lessonRepository.findById(cpOpt.get().getLastLessonId());
            if (lastL.isPresent()) {
                Lesson l = lastL.get();
                Optional<LessonProgress> lp = lessonProgressRepository.findByLessonId(l.getId());
                int positionSec = lp.map(LessonProgress::getPositionSeconds).orElse(0);
                return new CourseDto.ContinueLessonDto(l.getId(), l.getTitle(), positionSec);
            }
        }

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByPositionAsc(courseId);
        if (lessons.isEmpty()) {
            return null;
        }

        for (Lesson lesson : lessons) {
            Optional<LessonProgress> lp = lessonProgressRepository.findByLessonId(lesson.getId());
            if (lp.isEmpty() || !lp.get().getCompleted()) {
                int positionSec = lp.map(LessonProgress::getPositionSeconds).orElse(0);
                return new CourseDto.ContinueLessonDto(lesson.getId(), lesson.getTitle(), positionSec);
            }
        }

        Lesson last = lessons.get(lessons.size() - 1);
        return new CourseDto.ContinueLessonDto(last.getId(), last.getTitle(), 0);
    }
}
