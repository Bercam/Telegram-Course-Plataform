package com.bercam.courseplatform.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.ArrayList;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorResponse> handleAppException(AppException ex, HttpServletRequest request) {
        logger.warn("AppException capturada [{}]: {}", ex.getErrorCode(), ex.getMessage());
        ErrorCode code = ex.getErrorCode();
        ErrorResponse body = ErrorResponse.of(code, ex.getMessage(), request.getRequestURI());
        return ResponseEntity.status(code.getHttpStatus())
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ErrorResponse.ValidationError> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(new ErrorResponse.ValidationError(fe.getField(), fe.getDefaultMessage()));
        }

        logger.warn("Falha de validação em requisição [{}]: {} campo(s) inválido(s)", request.getRequestURI(), errors.size());
        ErrorResponse body = ErrorResponse.of(
                ErrorCode.VALIDATION_FAILED,
                "Parâmetros inválidos na requisição",
                request.getRequestURI(),
                errors
        );
        return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.getHttpStatus())
                .contentType(PROBLEM_JSON)
                .body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex, HttpServletRequest request) {
        logger.error("Erro inesperado no servidor [{}]:", request.getRequestURI(), ex);
        ErrorResponse body = ErrorResponse.of(
                ErrorCode.INTERNAL_ERROR,
                "Ocorreu um erro interno inesperado",
                request.getRequestURI()
        );
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.getHttpStatus())
                .contentType(PROBLEM_JSON)
                .body(body);
    }
}
