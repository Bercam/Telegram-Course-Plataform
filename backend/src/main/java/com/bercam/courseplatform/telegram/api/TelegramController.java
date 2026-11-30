package com.bercam.courseplatform.telegram.api;

import com.bercam.courseplatform.course.domain.CourseRepository;
import com.bercam.courseplatform.telegram.domain.TelegramChatDto;
import com.bercam.courseplatform.telegram.domain.TelegramConnectionDto;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/telegram")
public class TelegramController {

    private final TelegramClientPort telegramClient;
    private final CourseRepository courseRepository;

    public TelegramController(TelegramClientPort telegramClient, CourseRepository courseRepository) {
        this.telegramClient = telegramClient;
        this.courseRepository = courseRepository;
    }

    @GetMapping("/connection")
    public ResponseEntity<TelegramConnectionDto> getConnection() {
        return ResponseEntity.ok(telegramClient.getConnectionStatus());
    }

    @PostMapping("/connection")
    public CompletableFuture<ResponseEntity<TelegramConnectionDto>> startConnection(@Valid @RequestBody PhoneAuthRequest request) {
        return telegramClient.startAuthentication(request.phoneNumber())
                .thenApply(v -> ResponseEntity.accepted().body(telegramClient.getConnectionStatus()));
    }

    @PostMapping("/connection/code")
    public CompletableFuture<ResponseEntity<TelegramConnectionDto>> submitCode(@Valid @RequestBody CodeAuthRequest request) {
        return telegramClient.submitCode(request.code())
                .thenApply(v -> ResponseEntity.ok(telegramClient.getConnectionStatus()));
    }

    @PostMapping("/connection/password")
    public CompletableFuture<ResponseEntity<TelegramConnectionDto>> submitPassword(@Valid @RequestBody PasswordAuthRequest request) {
        return telegramClient.submitPassword(request.password())
                .thenApply(v -> ResponseEntity.ok(telegramClient.getConnectionStatus()));
    }

    @GetMapping("/chats")
    public ResponseEntity<ChatListResponse<TelegramChatDto>> listChats(@RequestParam(defaultValue = "50") int limit,
                                                                      @RequestParam(required = false) String query) {
        List<TelegramChatDto> chats;
        if (query != null && !query.isBlank()) {
            chats = telegramClient.searchChats(query, limit);
        } else {
            chats = telegramClient.listChats(limit);
        }

        // Atualiza a flag isAlreadyAdded consultando a base de cursos locais ativos
        List<TelegramChatDto> decoratedChats = chats.stream().map(c -> {
            boolean added = courseRepository.existsActiveByChatId(c.chatId());
            return new TelegramChatDto(c.chatId(), c.title(), c.type(), added);
        }).toList();

        return ResponseEntity.ok(new ChatListResponse<>(decoratedChats, null));
    }
}
