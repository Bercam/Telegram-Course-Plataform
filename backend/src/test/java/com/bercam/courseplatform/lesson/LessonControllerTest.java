package com.bercam.courseplatform.lesson;

import com.bercam.courseplatform.course.api.CourseDto;
import com.bercam.courseplatform.lesson.api.LessonController;
import com.bercam.courseplatform.lesson.api.LessonDetailDto;
import com.bercam.courseplatform.lesson.api.LessonDto;
import com.bercam.courseplatform.lesson.api.LessonListResponse;
import com.bercam.courseplatform.lesson.application.LessonService;
import com.bercam.courseplatform.lesson.domain.MediaStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LessonController.class)
class LessonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LessonService lessonService;

    @Test
    @DisplayName("GET /api/v1/courses/{courseId}/lessons retorna lista de aulas")
    void listLessonsEndpoint() throws Exception {
        LessonDto dto = new LessonDto(1L, "Introdução", 600, 1, MediaStatus.READY, false, BigDecimal.valueOf(25.0), "Módulo 1", "Tópico 1", "#F001");
        when(lessonService.listLessons(10L, null, 50))
                .thenReturn(new LessonListResponse(List.of(dto), null));

        mockMvc.perform(get("/api/v1/courses/10/lessons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Introdução"))
                .andExpect(jsonPath("$.items[0].mediaStatus").value("READY"))
                .andExpect(jsonPath("$.items[0].moduleTitle").value("Módulo 1"))
                .andExpect(jsonPath("$.items[0].hashtag").value("#F001"));
    }

    @Test
    @DisplayName("GET /api/v1/lessons/{lessonId} retorna detalhe da aula")
    void getLessonDetailEndpoint() throws Exception {
        LessonDetailDto detail = new LessonDetailDto(
                5L, 10L, 999L, "Streams em Java", "Desc", 1, 1200,
                MediaStatus.READY, true, BigDecimal.valueOf(100.0), 1200,
                "Módulo 1", "Tópico 1", "#F005"
        );
        when(lessonService.getLesson(5L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/lessons/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Streams em Java"))
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/courses/{courseId}/continue retorna aula ou 204")
    void getContinueLessonEndpoint() throws Exception {
        when(lessonService.getContinueLesson(10L))
                .thenReturn(Optional.of(new CourseDto.ContinueLessonDto(5L, "Aula 5", 300)));

        mockMvc.perform(get("/api/v1/courses/10/continue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Aula 5"))
                .andExpect(jsonPath("$.positionSeconds").value(300));

        when(lessonService.getContinueLesson(20L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/v1/courses/20/continue"))
                .andExpect(status().isNoContent());
    }
}
