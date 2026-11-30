package com.bercam.courseplatform.lesson.application;

import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseProgress;
import com.bercam.courseplatform.course.domain.CourseProgressRepository;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
public class ProgressService {

    private static final Logger logger = LoggerFactory.getLogger(ProgressService.class);

    private final LessonRepository lessonRepository;
    private final LessonProgressRepository progressRepository;
    private final CourseProgressRepository courseProgressRepository;

    public ProgressService(LessonRepository lessonRepository,
                           LessonProgressRepository progressRepository,
                           CourseProgressRepository courseProgressRepository) {
        this.lessonRepository = lessonRepository;
        this.progressRepository = progressRepository;
        this.courseProgressRepository = courseProgressRepository;
    }

    @Transactional(readOnly = true)
    public LessonProgress getProgress(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Aula não encontrada: " + lessonId));
        return progressRepository.findByLessonId(lessonId)
                .orElseGet(() -> new LessonProgress(lesson));
    }

    @Transactional
    public LessonProgress saveProgress(Long lessonId, int positionSeconds, long revision) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Aula não encontrada: " + lessonId));

        int duration = lesson.getDurationSeconds();
        if (positionSeconds < 0 || (duration > 0 && positionSeconds > duration)) {
            throw new AppException(ErrorCode.INVALID_REQUEST, "Posição inválida para a aula.");
        }

        LessonProgress progress = progressRepository.findByLessonId(lessonId)
                .orElseGet(() -> new LessonProgress(lesson));

        // Idempotência e ordenação de sequência/revisão
        if (revision <= progress.getRevision() && progress.getRevision() > 0) {
            logger.info("Revisão {} ignorada (atual: {}) para a aula {}", revision, progress.getRevision(), lessonId);
            return progress;
        }

        progress.setPositionSeconds(positionSeconds);
        progress.setRevision(revision);
        progress.setLastWatchedAt(Instant.now());
        progress.setUpdatedAt(Instant.now());

        // Conclusão com regra de 90% (FR-015 / Spec)
        if (duration > 0 && positionSeconds >= 0.9 * duration) {
            progress.setCompleted(true);
        }

        LessonProgress saved = progressRepository.save(progress);

        // Agregação de progresso do curso (T052)
        updateCourseProgress(lesson.getCourse(), lesson.getId());

        return saved;
    }

    private void updateCourseProgress(Course course, Long lastLessonId) {
        int totalLessons = lessonRepository.countByCourseId(course.getId());
        if (totalLessons == 0) return;

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByPositionAsc(course.getId());
        int completedCount = 0;
        for (Lesson l : lessons) {
            if (progressRepository.findByLessonId(l.getId()).map(LessonProgress::getCompleted).orElse(false)) {
                completedCount++;
            }
        }

        BigDecimal progressPct = BigDecimal.valueOf((double) completedCount / totalLessons * 100)
                .setScale(2, RoundingMode.HALF_UP);

        CourseProgress cp = courseProgressRepository.findByCourseId(course.getId())
                .orElseGet(() -> new CourseProgress(course));

        cp.setCompletedLessons(completedCount);
        cp.setProgressPercentage(progressPct);
        cp.setLastLessonId(lastLessonId);
        cp.preUpdate();
        courseProgressRepository.save(cp);

        // Atualiza updatedAt do curso para que ele fique em primeiro lugar nos cursos recentes
        course.setUpdatedAt(Instant.now());
    }
}
