package com.bercam.courseplatform.lesson.api;

import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.lesson.application.LessonService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class LessonController {

    private final LessonService lessonService;

    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @GetMapping("/courses/{courseId}/lessons")
    public ResponseEntity<LessonListResponse> listLessons(
            @PathVariable Long courseId,
            @RequestParam(required = false) Integer cursor,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(lessonService.listLessons(courseId, cursor, size));
    }

    @GetMapping("/lessons/{lessonId}")
    public ResponseEntity<LessonDetailDto> getLesson(@PathVariable Long lessonId) {
        return ResponseEntity.ok(lessonService.getLesson(lessonId));
    }

    @GetMapping("/courses/{courseId}/continue")
    public ResponseEntity<CourseDto.ContinueLessonDto> getContinueLesson(@PathVariable Long courseId) {
        return lessonService.getContinueLesson(courseId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
