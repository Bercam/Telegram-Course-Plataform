package com.bercam.courseplatform.telegram.domain.port;

import com.bercam.courseplatform.telegram.domain.TelegramChatDto;
import com.bercam.courseplatform.telegram.domain.TelegramConnectionDto;
import com.bercam.courseplatform.telegram.domain.TelegramMessageDto;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Porta de abstração para a integração Telegram.
 * Isola o domínio do backend dos tipos internos da TDLib.
 */
public interface TelegramClientPort {

    TelegramConnectionDto getConnectionStatus();

    CompletableFuture<Void> startAuthentication(String phoneNumber);

    CompletableFuture<Void> submitCode(String code);

    CompletableFuture<Void> submitPassword(String password);

    List<TelegramChatDto> listChats(int limit);

    List<TelegramChatDto> searchChats(String query, int limit);

    TelegramChatDto getChat(long chatId);

    String fetchChatPhoto(long chatId);

    List<TelegramMessageDto> fetchChatHistory(long chatId, long fromMessageId, int limit);

    CompletableFuture<String> downloadFile(int telegramFileId);

    default CompletableFuture<String> downloadMessageFile(long chatId, long messageId, int fallbackFileId) {
        return downloadFile(fallbackFileId);
    }

    /**
     * Inicia streaming de um arquivo do Telegram: hidrata o file_reference,
     * solicita DownloadFile com prioridade máxima e retorna imediatamente
     * o caminho local parcial (pode ainda estar sendo baixado). O chamador
     * deve usar range reads sobre o arquivo parcial e aguardar bytes disponíveis.
     * Retorna null se a hidratação falhar.
     */
    default CompletableFuture<String> startStreamingDownload(long chatId, long messageId, int fallbackFileId) {
        return downloadMessageFile(chatId, messageId, fallbackFileId);
    }

    String fetchSyllabusText(long chatId);
}
