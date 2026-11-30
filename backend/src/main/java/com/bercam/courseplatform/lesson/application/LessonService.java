package com.bercam.courseplatform.lesson.application;

import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.course.domain.Course;
import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.lesson.api.LessonDetailDto;
import com.bercam.courseplatform.lesson.api.LessonDto;
import com.bercam.courseplatform.lesson.api.LessonListResponse;
import com.bercam.courseplatform.lesson.domain.Lesson;
import com.bercam.courseplatform.lesson.domain.LessonRepository;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.progress.domain.LessonProgressRepository;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class LessonService {

    private final LessonRepository lessonRepository;
    private final CourseRepository courseRepository;
    private final LessonProgressRepository lessonProgressRepository;

    public LessonService(LessonRepository lessonRepository,
                         CourseRepository courseRepository,
                         LessonProgressRepository lessonProgressRepository) {
        this.lessonRepository = lessonRepository;
        this.courseRepository = courseRepository;
        this.lessonProgressRepository = lessonProgressRepository;
    }

    @Transactional(readOnly = true)
    public LessonListResponse listLessons(Long courseId, Integer cursor, int size) {
        if (!courseRepository.existsById(courseId)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId);
        }

        List<Lesson> allLessons = lessonRepository.findByCourseIdOrderByPositionAsc(courseId);

        // Paginação por cursor baseado em posição
        int startIdx = 0;
        if (cursor != null) {
            for (int i = 0; i < allLessons.size(); i++) {
                if (allLessons.get(i).getPosition() > cursor) {
                    startIdx = i;
                    break;
                }
                if (i == allLessons.size() - 1) {
                    startIdx = allLessons.size();
                }
            }
        }

        int effectiveSize = (size <= 0) ? allLessons.size() : size;
        int endIdx = Math.min(startIdx + effectiveSize, allLessons.size());
        List<Lesson> paged = allLessons.subList(startIdx, endIdx);

        List<LessonDto> dtos = new ArrayList<>();
        for (Lesson lesson : paged) {
            Optional<LessonProgress> progOpt = lessonProgressRepository.findByLessonId(lesson.getId());
            boolean completed = progOpt.map(LessonProgress::getCompleted).orElse(false);
            int posSec = progOpt.map(LessonProgress::getPositionSeconds).orElse(0);

            BigDecimal progressPct = BigDecimal.ZERO;
            if (lesson.getDurationSeconds() > 0) {
                progressPct = BigDecimal.valueOf((double) posSec / lesson.getDurationSeconds() * 100)
                        .setScale(2, RoundingMode.HALF_UP);
                if (progressPct.compareTo(BigDecimal.valueOf(100)) > 0) {
                    progressPct = BigDecimal.valueOf(100);
                }
            }

            dtos.add(new LessonDto(
                    lesson.getId(),
                    lesson.getTitle(),
                    lesson.getDurationSeconds(),
                    lesson.getPosition(),
                    lesson.getMediaStatus(),
                    completed,
                    progressPct,
                    lesson.getModuleTitle(),
                    lesson.getTopicTitle(),
                    lesson.getHashtag()
            ));
        }

        String nextCursor = endIdx < allLessons.size() && !paged.isEmpty()
                ? String.valueOf(paged.get(paged.size() - 1).getPosition())
                : null;

        return new LessonListResponse(dtos, nextCursor);
    }

    @Transactional(readOnly = true)
    public LessonDetailDto getLesson(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Aula não encontrada: " + lessonId));

        Optional<LessonProgress> progOpt = lessonProgressRepository.findByLessonId(lessonId);
        boolean completed = progOpt.map(LessonProgress::getCompleted).orElse(false);
        int posSec = progOpt.map(LessonProgress::getPositionSeconds).orElse(0);

        BigDecimal progressPct = BigDecimal.ZERO;
        if (lesson.getDurationSeconds() > 0) {
            progressPct = BigDecimal.valueOf((double) posSec / lesson.getDurationSeconds() * 100)
                    .setScale(2, RoundingMode.HALF_UP);
            if (progressPct.compareTo(BigDecimal.valueOf(100)) > 0) {
                progressPct = BigDecimal.valueOf(100);
            }
        }

        return new LessonDetailDto(
                lesson.getId(),
                lesson.getCourse().getId(),
                lesson.getTelegramMessageId(),
                lesson.getTitle(),
                lesson.getDescription(),
                lesson.getPosition(),
                lesson.getDurationSeconds(),
                lesson.getMediaStatus(),
                completed,
                progressPct,
                posSec,
                lesson.getModuleTitle(),
                lesson.getTopicTitle(),
                lesson.getHashtag()
        );
    }

    @Transactional(readOnly = true)
    public Optional<CourseDto.ContinueLessonDto> getContinueLesson(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Curso não encontrado: " + courseId);
        }

        List<Lesson> lessons = lessonRepository.findByCourseIdOrderByPositionAsc(courseId);
        if (lessons.isEmpty()) {
            return Optional.empty();
        }

        // 1. Procura a primeira aula não concluída
        for (Lesson lesson : lessons) {
            Optional<LessonProgress> lp = lessonProgressRepository.findByLessonId(lesson.getId());
            if (lp.isEmpty() || !lp.get().getCompleted()) {
                int positionSec = lp.map(LessonProgress::getPositionSeconds).orElse(0);
                return Optional.of(new CourseDto.ContinueLessonDto(lesson.getId(), lesson.getTitle(), positionSec));
            }
        }

        // 2. Se todas estão concluídas, retorna a última
        Lesson last = lessons.get(lessons.size() - 1);
        return Optional.of(new CourseDto.ContinueLessonDto(last.getId(), last.getTitle(), 0));
    }
}
