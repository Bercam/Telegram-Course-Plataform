package com.bercam.courseplatform.lesson.api;

import com.bercam.courseplatform.lesson.application.ProgressService;
import com.bercam.courseplatform.progress.domain.LessonProgress;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/lessons/{lessonId}")
public class ProgressController {

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @GetMapping("/progress")
    public ResponseEntity<LessonProgressResponse> getProgress(@PathVariable Long lessonId) {
        LessonProgress progress = progressService.getProgress(lessonId);
        int duration = progress.getLesson() != null ? progress.getLesson().getDurationSeconds() : 0;
        BigDecimal percentage = BigDecimal.ZERO;
        if (duration > 0) {
            percentage = BigDecimal.valueOf((double) progress.getPositionSeconds() / duration * 100)
                    .setScale(2, RoundingMode.HALF_UP);
        }

        LessonProgressResponse response = new LessonProgressResponse(
                lessonId,
                progress.getPositionSeconds(),
                progress.getCompleted(),
                percentage,
                progress.getUpdatedAt(),
                progress.getRevision()
        );
        return ResponseEntity.ok(response);
    }

    @PutMapping("/progress")
    public ResponseEntity<LessonProgressResponse> updateProgress(
            @PathVariable Long lessonId,
            @RequestBody LessonProgressUpdateRequest request) {
        if (request == null || request.positionSeconds() == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST, "Payload incompleto: positionSeconds é obrigatório.");
        }

        // Suporta clientSequence ou revision
        long sequence = request.clientSequence() != null ? request.clientSequence()
                : (request.revision() != null ? request.revision() : 1L);

        LessonProgress saved = progressService.saveProgress(
                lessonId,
                request.positionSeconds(),
                sequence
        );

        int duration = saved.getLesson() != null ? saved.getLesson().getDurationSeconds() : 0;
        BigDecimal percentage = BigDecimal.ZERO;
        if (duration > 0) {
            percentage = BigDecimal.valueOf((double) saved.getPositionSeconds() / duration * 100)
                    .setScale(2, RoundingMode.HALF_UP);
        }

        LessonProgressResponse response = new LessonProgressResponse(
                lessonId,
                saved.getPositionSeconds(),
                saved.getCompleted(),
                percentage,
                saved.getUpdatedAt(),
                saved.getRevision()
        );
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}

record LessonProgressResponse(
        Long lessonId,
        int positionSeconds,
        boolean completed,
        BigDecimal progressPercentage,
        Instant updatedAt,
        long revision
) {}

record LessonProgressUpdateRequest(
        Integer positionSeconds,
        Integer durationSeconds,
        Long clientSequence,
        Long revision
) {}
