package com.bercam.courseplatform.course.api;

import com.bercam.courseplatform.course.application.CourseService;
import com.bercam.courseplatform.sync.application.SyncService;
import com.bercam.courseplatform.sync.domain.SyncStatusDto;
import com.bercam.courseplatform.telegram.api.ChatListResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.List;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courseService;
    private final SyncService syncService;

    public CourseController(CourseService courseService, SyncService syncService) {
        this.courseService = courseService;
        this.syncService = syncService;
    }

    @GetMapping
    public ResponseEntity<ChatListResponse<CourseDto>> listCourses() {
        List<CourseDto> courses = courseService.listActiveCourses();
        return ResponseEntity.ok(new ChatListResponse<>(courses, null));
    }

    @PostMapping
    public ResponseEntity<CourseDto> addCourse(@Valid @RequestBody AddCourseRequest request) {
        CourseDto created = courseService.addCourse(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(created);
    }

    @GetMapping("/{courseId}")
    public ResponseEntity<CourseDto> getCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(courseService.getCourse(courseId));
    }

    @GetMapping("/{courseId}/cover")
    public ResponseEntity<Resource> getCourseCover(@PathVariable Long courseId) {
        return courseService.getCourseCoverFile(courseId)
                .map(file -> {
                    MediaType mediaType = file.getName().toLowerCase().endsWith(".png")
                            ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
                    return ResponseEntity.ok()
                            .contentType(mediaType)
                            .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                            .body((Resource) new FileSystemResource(file));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{courseId}")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long courseId) {
        courseService.deleteCourse(courseId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{courseId}/sync")
    public ResponseEntity<SyncStatusDto> triggerSync(@PathVariable Long courseId) {
        syncService.startAsyncSync(courseId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(syncService.getSyncStatus(courseId));
    }

    @GetMapping("/{courseId}/sync-status")
    public ResponseEntity<SyncStatusDto> getSyncStatus(@PathVariable Long courseId) {
        return ResponseEntity.ok(syncService.getSyncStatus(courseId));
    }
}
