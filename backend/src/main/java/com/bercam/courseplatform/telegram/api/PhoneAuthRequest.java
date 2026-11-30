package com.bercam.courseplatform.telegram.api;

import jakarta.validation.constraints.NotBlank;

public record PhoneAuthRequest(@NotBlank String phoneNumber) {}
