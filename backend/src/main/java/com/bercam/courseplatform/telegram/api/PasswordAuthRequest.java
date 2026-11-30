package com.bercam.courseplatform.telegram.api;

import jakarta.validation.constraints.NotBlank;

public record PasswordAuthRequest(@NotBlank String password) {}
