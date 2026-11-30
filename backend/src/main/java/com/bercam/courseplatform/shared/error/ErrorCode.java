package com.bercam.courseplatform.shared.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    RESOURCE_NOT_FOUND("Recurso não encontrado", HttpStatus.NOT_FOUND),
    DUPLICATE_RESOURCE("Recurso já existente", HttpStatus.CONFLICT),
    INVALID_OPERATION("Operação inválida no estado atual", HttpStatus.BAD_REQUEST),
    VALIDATION_FAILED("Dados de requisição inválidos", HttpStatus.UNPROCESSABLE_ENTITY),
    INTEGRATION_ERROR("Falha na comunicação com o Telegram/TDLib", HttpStatus.BAD_GATEWAY),
    MEDIA_UNAVAILABLE("Arquivo de mídia indisponível ou em processamento", HttpStatus.CONFLICT),
    INTERNAL_ERROR("Erro interno do servidor", HttpStatus.INTERNAL_SERVER_ERROR),
    NOT_FOUND("Recurso não encontrado", HttpStatus.NOT_FOUND),
    CONFLICT("Conflito de recurso", HttpStatus.CONFLICT),
    INVALID_REQUEST("Requisição inválida", HttpStatus.BAD_REQUEST);

    private final String defaultMessage;
    private final HttpStatus httpStatus;

    ErrorCode(String defaultMessage, HttpStatus httpStatus) {
        this.defaultMessage = defaultMessage;
        this.httpStatus = httpStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
