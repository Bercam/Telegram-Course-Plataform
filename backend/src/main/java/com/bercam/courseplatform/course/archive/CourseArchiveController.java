package com.bercam.courseplatform.course.archive;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseArchiveController {
    private final CourseArchiveService archiveService;

    public CourseArchiveController(CourseArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    @PostMapping("/{courseId}/exports")
    public ResponseEntity<CourseExportResponse> start(@PathVariable Long courseId,
                                                       @RequestBody CourseExportRequest request) {
        return ResponseEntity.accepted().body(archiveService.startExport(courseId, request.structure()));
    }

    @GetMapping("/exports/{jobId}")
    public ResponseEntity<CourseExportResponse> status(@PathVariable UUID jobId) {
        return ResponseEntity.ok(archiveService.getStatus(jobId));
    }

    @GetMapping("/exports/{jobId}/download")
    public ResponseEntity<FileSystemResource> download(@PathVariable UUID jobId) {
        var file = archiveService.getCompletedArchive(jobId).toFile();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(file.length())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(archiveService.getDownloadFilename(jobId), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(file));
    }
}
