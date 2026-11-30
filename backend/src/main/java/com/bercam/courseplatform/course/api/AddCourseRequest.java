package com.bercam.courseplatform.course.api;

import jakarta.validation.constraints.NotNull;

public record AddCourseRequest(@NotNull Long telegramChatId) {}
