package com.bercam.courseplatform.shared.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        URI type,
        String title,
        int status,
        String detail,
        String instance,
        String code,
        Instant timestamp,
        List<ValidationError> invalidParams
) {
    public record ValidationError(String name, String reason) {}

    public static ErrorResponse of(ErrorCode code, String detail, String instance, List<ValidationError> errors) {
        URI typeUri = URI.create("urn:problem-type:" + code.name().toLowerCase().replace('_', '-'));
        return new ErrorResponse(
                typeUri,
                code.getDefaultMessage(),
                code.getHttpStatus().value(),
                detail != null ? detail : code.getDefaultMessage(),
                instance,
                code.name(),
                Instant.now(),
                (errors != null && !errors.isEmpty()) ? errors : null
        );
    }

    public static ErrorResponse of(ErrorCode code, String detail, String instance) {
        return of(code, detail, instance, List.of());
    }

    public static ErrorResponse of(ErrorCode code, String detail) {
        return of(code, detail, null, List.of());
    }
}
