package com.bercam.courseplatform.telegram.infrastructure;

import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import com.bercam.courseplatform.telegram.domain.*;
import com.bercam.courseplatform.telegram.domain.port.TelegramClientPort;
import it.tdlight.Init;
import it.tdlight.client.APIToken;
import it.tdlight.client.AuthenticationSupplier;
import it.tdlight.client.SimpleTelegramClient;
import it.tdlight.client.SimpleTelegramClientFactory;
import it.tdlight.client.TDLibSettings;
import it.tdlight.jni.TdApi;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class TdLibTelegramAdapter implements TelegramClientPort {

    private static final Logger logger = LoggerFactory.getLogger(TdLibTelegramAdapter.class);

    private static final Set<String> VIDEO_EXTENSIONS = Set.of(
            ".mp4", ".mkv", ".mov", ".avi", ".webm", ".m4v", ".flv", ".ts", ".wmv", ".3gp"
    );

    @Value("${app.tdlib.session-path:./.tdlib-session}")
    private String sessionPathStr;

    @Value("${app.tdlib.api-id:0}")
    private int configApiId;

    @Value("${app.tdlib.api-hash:}")
    private String configApiHash;

    private SimpleTelegramClientFactory clientFactory;
    private SimpleTelegramClient client;
    private final AtomicReference<TelegramConnectionStatus> connectionStatus = new AtomicReference<>(TelegramConnectionStatus.NOT_AUTHENTICATED);
    private final ConcurrentHashMap<Integer, CompletableFuture<String>> fileDownloadFutures = new ConcurrentHashMap<>();
    private String phoneNumberHint;
    private boolean initialized = false;

    @PostConstruct
    public synchronized void init() {
        try {
            logger.info("Inicializando Adaptador TDLib Telegram...");
            Init.init();

            ResolvedCredentials creds = resolveCredentials();
            if (creds == null) {
                logger.warn("Credenciais do Telegram não localizadas no ambiente ou .env. Adaptador em modo NOT_AUTHENTICATED.");
                connectionStatus.set(TelegramConnectionStatus.NOT_AUTHENTICATED);
                return;
            }

            Path sessionDir = Paths.get(sessionPathStr);
            Files.createDirectories(sessionDir.resolve("data"));
            Files.createDirectories(sessionDir.resolve("files"));

            APIToken apiToken = new APIToken(creds.apiId(), creds.apiHash());
            TDLibSettings settings = TDLibSettings.create(apiToken);
            settings.setDatabaseDirectoryPath(sessionDir.resolve("data"));
            settings.setDownloadedFilesDirectoryPath(sessionDir.resolve("files"));
            settings.setDeviceModel("PC 64bit");
            settings.setSystemVersion("Windows 11");
            settings.setApplicationVersion("0.1.0");

            this.clientFactory = new SimpleTelegramClientFactory();
            var builder = clientFactory.builder(settings);

            builder.addUpdatesHandler(u -> {});
            builder.addUpdateHandler(TdApi.UpdateAuthorizationState.class, this::onAuthorizationStateUpdate);
            builder.addUpdateHandler(TdApi.UpdateFile.class, this::onFileUpdate);

            this.client = builder.build(AuthenticationSupplier.consoleLogin());
            this.client.execute(new TdApi.SetLogVerbosityLevel(1));
            this.initialized = true;
            logger.info("Cliente TDLib iniciado com sucesso!");
        } catch (Exception e) {
            logger.error("Falha ao inicializar TDLib adapter:", e);
            connectionStatus.set(TelegramConnectionStatus.ERROR);
        }
    }

    private void onAuthorizationStateUpdate(TdApi.UpdateAuthorizationState update) {
        TdApi.AuthorizationState state = update.authorizationState;
        logger.info("Estado TDLib atualizado: {}", state.getClass().getSimpleName());

        if (state instanceof TdApi.AuthorizationStateWaitPhoneNumber) {
            connectionStatus.set(TelegramConnectionStatus.WAITING_PHONE);
        } else if (state instanceof TdApi.AuthorizationStateWaitCode) {
            connectionStatus.set(TelegramConnectionStatus.WAITING_CODE);
        } else if (state instanceof TdApi.AuthorizationStateWaitPassword) {
            connectionStatus.set(TelegramConnectionStatus.WAITING_PASSWORD);
        } else if (state instanceof TdApi.AuthorizationStateReady) {
            connectionStatus.set(TelegramConnectionStatus.READY);
            try {
                TdApi.User me = client.getMeAsync().get(5, TimeUnit.SECONDS);
                if (me.phoneNumber != null && me.phoneNumber.length() >= 4) {
                    this.phoneNumberHint = "***" + me.phoneNumber.substring(me.phoneNumber.length() - 4);
                }
                logger.info("Conta Telegram conectada: ID={}, Nome='{}'", me.id, me.firstName);
            } catch (Exception ignored) {}
        } else if (state instanceof TdApi.AuthorizationStateClosed) {
            connectionStatus.set(TelegramConnectionStatus.NOT_AUTHENTICATED);
        }
    }

    @Override
    public TelegramConnectionDto getConnectionStatus() {
        return new TelegramConnectionDto(connectionStatus.get(), phoneNumberHint);
    }

    @Override
    public CompletableFuture<Void> startAuthentication(String phoneNumber) {
        if (!initialized || client == null) {
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado");
        }
        return client.send(new TdApi.SetAuthenticationPhoneNumber(phoneNumber, null))
                .thenAccept(ok -> logger.info("Telefone enviado para autenticação Telegram"));
    }

    @Override
    public CompletableFuture<Void> submitCode(String code) {
        if (!initialized || client == null) {
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado");
        }
        return client.send(new TdApi.CheckAuthenticationCode(code))
                .thenAccept(ok -> logger.info("Código de verificação enviado para autenticação Telegram"));
    }

    @Override
    public CompletableFuture<Void> submitPassword(String password) {
        if (!initialized || client == null) {
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado");
        }
        return client.send(new TdApi.CheckAuthenticationPassword(password))
                .thenAccept(ok -> logger.info("Senha 2FA enviada para autenticação Telegram"));
    }

    @Override
    public List<TelegramChatDto> listChats(int limit) {
        if (connectionStatus.get() != TelegramConnectionStatus.READY) {
            logger.warn("Tentativa de listar chats sem conexão READY");
            return Collections.emptyList();
        }

        try {
            // TDLib retorna 404: Not Found quando a lista de chats já foi toda carregada.
            // Ignoramos a exceção para prosseguir com a leitura dos chats já carregados no cliente.
            try {
                client.loadChatListMainAsync().get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                logger.debug("loadChatListMainAsync finalizado ou já carregado (404 esperado no TDLib quando chega ao fim): {}", e.getMessage());
            }

            TdApi.Chats chats = null;
            try {
                chats = client.send(new TdApi.GetChats(new TdApi.ChatListMain(), Math.min(limit, 100)))
                        .get(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                logger.warn("GetChats retornou erro, tentando obter chats conhecidos: {}", e.getMessage());
            }

            List<TelegramChatDto> result = new ArrayList<>();
            if (chats != null && chats.chatIds != null) {
                for (long chatId : chats.chatIds) {
                    try {
                        TdApi.Chat chat = client.send(new TdApi.GetChat(chatId)).get(5, TimeUnit.SECONDS);
                        if (chat != null) {
                            String type = chat.type instanceof TdApi.ChatTypeSupergroup ? "SUPERGROUP" :
                                    chat.type instanceof TdApi.ChatTypeBasicGroup ? "BASIC_GROUP" :
                                            chat.type instanceof TdApi.ChatTypePrivate ? "PRIVATE" : "OTHER";

                            result.add(new TelegramChatDto(chat.id, chat.title, type, false));
                        }
                    } catch (Exception e) {
                        logger.debug("Erro ao obter chat {}: {}", chatId, e.getMessage());
                    }
                }
            }
            return result;
        } catch (Exception e) {
            logger.error("Erro ao listar chats via TDLib:", e);
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Falha ao consultar chats no Telegram: " + e.getMessage(), e);
        }
    }

    @Override
    public List<TelegramChatDto> searchChats(String query, int limit) {
        if (connectionStatus.get() != TelegramConnectionStatus.READY) {
            return Collections.emptyList();
        }
        if (query == null || query.isBlank()) {
            return listChats(limit);
        }

        try {
            int requestLimit = Math.min(Math.max(limit, 1), 100);
            TdApi.Chats found = client.send(new TdApi.SearchChats(query.trim(), null, requestLimit))
                    .get(10, TimeUnit.SECONDS);

            List<TelegramChatDto> result = new ArrayList<>();
            if (found != null && found.chatIds != null) {
                for (long chatId : found.chatIds) {
                    try {
                        TdApi.Chat chat = client.send(new TdApi.GetChat(chatId)).get(5, TimeUnit.SECONDS);
                        if (chat != null) {
                            String type = chat.type instanceof TdApi.ChatTypeSupergroup ? "SUPERGROUP" :
                                    chat.type instanceof TdApi.ChatTypeBasicGroup ? "BASIC_GROUP" :
                                            chat.type instanceof TdApi.ChatTypePrivate ? "PRIVATE" : "OTHER";

                            result.add(new TelegramChatDto(chat.id, chat.title, type, false));
                        }
                    } catch (Exception e) {
                        logger.debug("Erro ao obter chat pesquisado {}: {}", chatId, e.getMessage());
                    }
                }
            }
            return result;
        } catch (Exception e) {
            logger.warn("Erro ao buscar chats por query '{}': {}", query, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public TelegramChatDto getChat(long chatId) {
        if (!initialized || client == null) {
            return null;
        }
        try {
            TdApi.Chat chat = client.send(new TdApi.GetChat(chatId)).get(5, TimeUnit.SECONDS);
            if (chat != null) {
                String type = chat.type instanceof TdApi.ChatTypeSupergroup ? "SUPERGROUP" :
                        chat.type instanceof TdApi.ChatTypeBasicGroup ? "BASIC_GROUP" :
                                chat.type instanceof TdApi.ChatTypePrivate ? "PRIVATE" : "OTHER";
                return new TelegramChatDto(chat.id, chat.title, type, false);
            }
        } catch (Exception e) {
            logger.warn("Erro ao obter chat {}: {}", chatId, e.getMessage());
        }
        return null;
    }

    @Override
    public String fetchChatPhoto(long chatId) {
        if (!initialized || client == null) {
            return null;
        }
        try {
            TdApi.Chat chat = client.send(new TdApi.GetChat(chatId)).get(5, TimeUnit.SECONDS);
            if (chat != null && chat.photo != null) {
                TdApi.File photoFile = chat.photo.small != null ? chat.photo.small : chat.photo.big;
                if (photoFile != null) {
                    if (photoFile.local != null && photoFile.local.isDownloadingCompleted
                            && photoFile.local.path != null && !photoFile.local.path.isBlank()) {
                        return photoFile.local.path;
                    }
                    try {
                        return downloadFile(photoFile.id).get(5, TimeUnit.SECONDS);
                    } catch (Exception ex) {
                        logger.debug("Download de foto de capa do chat {} falhou: {}", chatId, ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("Erro ao consultar foto do chat {}: {}", chatId, e.getMessage());
        }
        return null;
    }

    @Override
    public List<TelegramMessageDto> fetchChatHistory(long chatId, long fromMessageId, int limit) {
        if (connectionStatus.get() != TelegramConnectionStatus.READY) {
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Sessão Telegram não autenticada");
        }

        List<TelegramMessageDto> result = new ArrayList<>();
        Set<Long> seenMessageIds = new HashSet<>();
        // Busca em lotes de 100 (máximo do TDLib por chamada)
        final int PAGE_SIZE = 100;

        try {
            // 1. Busca indexada paginada por Vídeos nativos (SearchMessagesFilterVideo)
            //    Pagina usando nextFromSearchId até esgotar todos os resultados
            boolean videosExhausted = false;
            long videoFromSearchId = 0; // 0 = início da busca
            long videoFromMessageId = fromMessageId; // msg_id de referência
            while (!videosExhausted) {
                try {
                    TdApi.FoundChatMessages foundVideos = client.send(new TdApi.SearchChatMessages(
                            chatId, null, "", null, videoFromMessageId, videoFromSearchId == 0 ? 0 : (int) videoFromSearchId,
                            PAGE_SIZE, new TdApi.SearchMessagesFilterVideo()
                    )).get(15, TimeUnit.SECONDS);

                    if (foundVideos == null || foundVideos.messages == null || foundVideos.messages.length == 0) {
                        videosExhausted = true;
                        break;
                    }

                    for (TdApi.Message msg : foundVideos.messages) {
                        if (msg != null && seenMessageIds.add(msg.id)) {
                            TelegramMessageDto dto = mapMessageToDto(msg);
                            if (dto != null) {
                                result.add(dto);
                            }
                        }
                    }

                    // Pagina para o próximo lote usando o menor messageId do lote atual
                    if (foundVideos.messages.length < PAGE_SIZE) {
                        videosExhausted = true;
                    } else {
                        // Avança pelo messageId mais antigo do lote para buscar mensagens ainda mais antigas
                        long minId = Long.MAX_VALUE;
                        for (TdApi.Message m : foundVideos.messages) {
                            if (m.id < minId) minId = m.id;
                        }
                        if (minId == Long.MAX_VALUE || minId <= 0) {
                            videosExhausted = true;
                        } else {
                            videoFromMessageId = minId;
                            videoFromSearchId = 0;
                        }
                    }
                } catch (Exception e) {
                    logger.debug("Busca SearchMessagesFilterVideo não disponível para chat {}: {}", chatId, e.getMessage());
                    videosExhausted = true;
                }
            }

            // 2. Busca indexada paginada por Documentos de Vídeo (SearchMessagesFilterDocument)
            boolean docsExhausted = false;
            long docFromMessageId = fromMessageId;
            while (!docsExhausted) {
                try {
                    TdApi.FoundChatMessages foundDocs = client.send(new TdApi.SearchChatMessages(
                            chatId, null, "", null, docFromMessageId, 0, PAGE_SIZE, new TdApi.SearchMessagesFilterDocument()
                    )).get(15, TimeUnit.SECONDS);

                    if (foundDocs == null || foundDocs.messages == null || foundDocs.messages.length == 0) {
                        docsExhausted = true;
                        break;
                    }

                    for (TdApi.Message msg : foundDocs.messages) {
                        if (msg != null && seenMessageIds.add(msg.id)) {
                            TelegramMessageDto dto = mapMessageToDto(msg);
                            if (dto != null) {
                                result.add(dto);
                            }
                        }
                    }

                    if (foundDocs.messages.length < PAGE_SIZE) {
                        docsExhausted = true;
                    } else {
                        long minId = Long.MAX_VALUE;
                        for (TdApi.Message m : foundDocs.messages) {
                            if (m.id < minId) minId = m.id;
                        }
                        if (minId == Long.MAX_VALUE || minId <= 0) {
                            docsExhausted = true;
                        } else {
                            docFromMessageId = minId;
                        }
                    }
                } catch (Exception e) {
                    logger.debug("Busca SearchMessagesFilterDocument não disponível para chat {}: {}", chatId, e.getMessage());
                    docsExhausted = true;
                }
            }

            // 3. Fallback por GetChatHistory quando busca indexada não encontrou nada
            //    (canais sem índice de vídeo no TDLib ou conexão recente)
            if (result.isEmpty()) {
                long currentFrom = fromMessageId;
                int pagesChecked = 0;
                while (pagesChecked < 20) { // Percorre até 20 páginas (até 2000 mensagens)
                    pagesChecked++;
                    TdApi.Messages history = client.send(new TdApi.GetChatHistory(chatId, currentFrom, 0, PAGE_SIZE, false))
                            .get(15, TimeUnit.SECONDS);

                    if (history == null || history.messages == null || history.messages.length == 0) {
                        break;
                    }

                    for (TdApi.Message msg : history.messages) {
                        if (msg != null && seenMessageIds.add(msg.id)) {
                            TelegramMessageDto dto = mapMessageToDto(msg);
                            if (dto != null) {
                                result.add(dto);
                            }
                        }
                    }

                    currentFrom = history.messages[history.messages.length - 1].id;
                    if (history.messages.length < PAGE_SIZE) {
                        break;
                    }
                }
            }

            logger.info("fetchChatHistory para chat {}: {} mensagens de vídeo encontradas no total", chatId, result.size());
            return result;
        } catch (Exception e) {
            logger.error("Erro ao consultar histórico do chat {}:", chatId, e);
            throw new AppException(ErrorCode.INTEGRATION_ERROR, "Falha ao obter histórico de mensagens", e);
        }
    }

    private TelegramMessageDto mapMessageToDto(TdApi.Message msg) {
        Instant date = Instant.ofEpochSecond(msg.date);
        String caption = "";

        // Caso 1: Vídeo nativo do Telegram
        if (msg.content instanceof TdApi.MessageVideo mv && mv.video != null) {
            if (mv.caption != null && mv.caption.text != null) {
                caption = mv.caption.text;
            }
            String title = !caption.isBlank() ? caption.split("\n")[0] :
                    (mv.video.fileName != null && !mv.video.fileName.isBlank() ? mv.video.fileName : "Aula " + msg.id);

            long size = mv.video.video.expectedSize > 0 ? mv.video.video.expectedSize : mv.video.video.size;
            return new TelegramMessageDto(
                    msg.id,
                    msg.chatId,
                    title,
                    caption,
                    mv.video.duration,
                    mv.video.width,
                    mv.video.height,
                    size,
                    mv.video.mimeType != null ? mv.video.mimeType : "video/mp4",
                    (long) mv.video.video.id,
                    date
            );
        }

        // Caso 2: Vídeo enviado como Documento/Arquivo (muito comum em canais de cursos para manter qualidade sem compressão)
        if (msg.content instanceof TdApi.MessageDocument md && md.document != null) {
            String mime = md.document.mimeType != null ? md.document.mimeType.toLowerCase() : "";
            String fileName = md.document.fileName != null ? md.document.fileName.toLowerCase() : "";

            boolean isVideoDoc = mime.startsWith("video/") || VIDEO_EXTENSIONS.stream().anyMatch(fileName::endsWith);

            if (isVideoDoc) {
                if (md.caption != null && md.caption.text != null) {
                    caption = md.caption.text;
                }
                String title = !caption.isBlank() ? caption.split("\n")[0] :
                        (md.document.fileName != null && !md.document.fileName.isBlank() ? md.document.fileName : "Aula " + msg.id);

                String resolvedMime = mime.startsWith("video/") ? mime : "video/mp4";

                return new TelegramMessageDto(
                        msg.id,
                        msg.chatId,
                        title,
                        caption,
                        0, // Duração pode ser desconhecida até download
                        0,
                        0,
                        md.document.document.size,
                        resolvedMime,
                        (long) md.document.document.id,
                        date
                );
            }
        }

        // Caso 3: Animação / Vídeo curto
        if (msg.content instanceof TdApi.MessageAnimation ma && ma.animation != null) {
            if (ma.caption != null && ma.caption.text != null) {
                caption = ma.caption.text;
            }
            String title = !caption.isBlank() ? caption.split("\n")[0] :
                    (ma.animation.fileName != null && !ma.animation.fileName.isBlank() ? ma.animation.fileName : "Aula " + msg.id);

            long size = ma.animation.animation.expectedSize > 0 ? ma.animation.animation.expectedSize : ma.animation.animation.size;
            return new TelegramMessageDto(
                    msg.id,
                    msg.chatId,
                    title,
                    caption,
                    ma.animation.duration,
                    ma.animation.width,
                    ma.animation.height,
                    size,
                    ma.animation.mimeType != null ? ma.animation.mimeType : "video/mp4",
                    (long) ma.animation.animation.id,
                    date
            );
        }

        return null;
    }

    private void onFileUpdate(TdApi.UpdateFile update) {
        if (update != null && update.file != null) {
            int fileId = update.file.id;
            CompletableFuture<String> future = fileDownloadFutures.get(fileId);
            if (future != null) {
                if (update.file.local != null && update.file.local.isDownloadingCompleted) {
                    String localPath = update.file.local.path;
                    logger.info("Download do arquivo TDLib {} concluído em: {}", fileId, localPath);
                    future.complete(localPath);
                    fileDownloadFutures.remove(fileId);
                } else if (update.file.local != null && !future.isDone()
                        && update.file.local.downloadedSize > 0
                        && update.file.local.path != null && !update.file.local.path.isBlank()) {
                    // Bytes parciais disponíveis — resolve o future com o caminho parcial para streaming
                    logger.debug("Streaming parcial disponível para arquivo TDLib {}: {} bytes em {}",
                            fileId, update.file.local.downloadedSize, update.file.local.path);
                    // Apenas para startStreamingDownload (não completa o future do downloadFile normal)
                    // O future normal só resolve quando isDownloadingCompleted = true
                }
            }
        }
    }

    @Override
    public CompletableFuture<String> startStreamingDownload(long chatId, long messageId, int fallbackFileId) {
        if (!initialized || client == null) {
            CompletableFuture<String> f = new CompletableFuture<>();
            f.completeExceptionally(new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado"));
            return f;
        }

        CompletableFuture<String> streamFuture = new CompletableFuture<>();

        // Hidrata o file_reference e inicia o download com prioridade máxima.
        // Retorna o caminho local PARCIAL assim que o TDLib disponibilizar os primeiros bytes.
        client.send(new TdApi.OpenChat(chatId)).whenComplete((chatRes, chatErr) ->
            client.send(new TdApi.OpenMessageContent(chatId, messageId)).whenComplete((openRes, openErr) ->
                client.send(new TdApi.ViewMessages(chatId, new long[]{messageId}, null, false)).whenComplete((viewRes, viewErr) ->
                    client.send(new TdApi.GetMessages(chatId, new long[]{messageId})).whenComplete((msgs, err) -> {
                        TdApi.Message targetMsg = (msgs != null && msgs.messages != null && msgs.messages.length > 0)
                                ? msgs.messages[0] : null;

                        int fileId = fallbackFileId;
                        if (targetMsg != null) {
                            int fresh = extractFileIdFromMessage(targetMsg);
                            if (fresh != 0) fileId = fresh;
                            // Se já está completo localmente, retorna direto
                            String existingPath = getCompletedLocalPathFromMessage(targetMsg);
                            if (existingPath != null && !existingPath.isBlank()) {
                                streamFuture.complete(existingPath);
                                return;
                            }
                        }

                        final int finalFileId = fileId;
                        // Solicita download com prioridade 32 (máxima) e streaming=true
                        // O parâmetro synchronous=false retorna imediatamente com path parcial
                        client.send(new TdApi.DownloadFile(finalFileId, 32, 0, 0, false))
                                .whenComplete((file, dlError) -> {
                                    if (dlError != null) {
                                        logger.warn("Erro ao iniciar streaming download para arquivo {}: {}", finalFileId, dlError.getMessage());
                                        streamFuture.completeExceptionally(
                                                new AppException(ErrorCode.INTEGRATION_ERROR,
                                                        "Falha ao iniciar streaming: " + dlError.getMessage(), dlError));
                                        return;
                                    }
                                    if (file != null && file.local != null) {
                                        if (file.local.isDownloadingCompleted && file.local.path != null && !file.local.path.isBlank()) {
                                            // Já completo
                                            streamFuture.complete(file.local.path);
                                        } else if (file.local.path != null && !file.local.path.isBlank() && file.local.downloadedSize > 0) {
                                            // Parcialmente baixado — retorna o caminho parcial para streaming progressivo
                                            logger.info("Streaming progressivo iniciado para arquivo {}: {} bytes disponíveis em {}",
                                                    finalFileId, file.local.downloadedSize, file.local.path);
                                            streamFuture.complete(file.local.path);
                                            // Mantém o download em andamento via fileDownloadFutures para outros listeners
                                            fileDownloadFutures.putIfAbsent(finalFileId, new CompletableFuture<>());
                                        } else {
                                            // Ainda sem bytes: aguarda via UpdateFile
                                            CompletableFuture<String> waitForBytes = new CompletableFuture<>();
                                            fileDownloadFutures.put(finalFileId, waitForBytes);
                                            waitForBytes.whenComplete((path, waitErr) -> {
                                                if (waitErr != null) streamFuture.completeExceptionally(waitErr);
                                                else streamFuture.complete(path);
                                            });
                                        }
                                    } else {
                                        streamFuture.completeExceptionally(
                                                new AppException(ErrorCode.INTEGRATION_ERROR,
                                                        "TDLib retornou arquivo nulo para o fileId " + finalFileId));
                                    }
                                });
                    })
                )
            )
        );

        return streamFuture;
    }

    @Override
    public CompletableFuture<String> downloadMessageFile(long chatId, long messageId, int fallbackFileId) {
        if (!initialized || client == null) {
            CompletableFuture<String> f = new CompletableFuture<>();
            f.completeExceptionally(new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado"));
            return f;
        }

        // Se temos chatId e messageId válidos, emula a abertura da mídia no Telegram (OpenChat, OpenMessageContent e ViewMessages)
        // Isso revalida os file_references na nuvem do Telegram e registra o arquivo na sessão ativa do TDLib
        if (chatId != 0 && messageId != 0) {
            CompletableFuture<String> future = new CompletableFuture<>();

            // 1. Abre o chat no TDLib (como o app oficial faz ao navegar até o canal)
            client.send(new TdApi.OpenChat(chatId)).whenComplete((chatRes, chatErr) -> {
                // 2. Notifica o TDLib que o usuário abriu o conteúdo da mídia para reprodução
                client.send(new TdApi.OpenMessageContent(chatId, messageId)).whenComplete((openRes, openErr) -> {
                    // 3. Marca visualização no canal para renovar os file_references na nuvem
                    client.send(new TdApi.ViewMessages(chatId, new long[]{messageId}, null, false)).whenComplete((viewRes, viewErr) -> {

                        // 4. Busca a mensagem do servidor via GetMessages (busca remota na nuvem do Telegram)
                        client.send(new TdApi.GetMessages(chatId, new long[]{messageId})).whenComplete((msgs, err) -> {
                            TdApi.Message targetMsg = null;
                            if (msgs != null && msgs.messages != null && msgs.messages.length > 0 && msgs.messages[0] != null) {
                                targetMsg = msgs.messages[0];
                            }

                            if (targetMsg == null) {
                                // Tenta fallback por GetMessage local
                                client.send(new TdApi.GetMessage(chatId, messageId)).whenComplete((singleMsg, singleErr) -> {
                                    proceedWithDownload(singleMsg, fallbackFileId, chatId, messageId, future);
                                });
                            } else {
                                proceedWithDownload(targetMsg, fallbackFileId, chatId, messageId, future);
                            }
                        });
                    });
                });
            });

            return future;
        }

        return downloadFile(fallbackFileId);
    }

    private void proceedWithDownload(TdApi.Message msg, int fallbackFileId, long chatId, long messageId, CompletableFuture<String> future) {
        if (msg == null) {
            logger.warn("Mensagem {} no chat {} não pôde ser recuperada da nuvem. Tentando fallbackFileId {}",
                    messageId, chatId, fallbackFileId);
            downloadFile(fallbackFileId).whenComplete((path, err) -> {
                if (err != null) future.completeExceptionally(err);
                else future.complete(path);
            });
            return;
        }

        String completedPath = getCompletedLocalPathFromMessage(msg);
        if (completedPath != null && !completedPath.isBlank()) {
            logger.info("Mídia da mensagem {} no chat {} já disponível localmente em: {}", messageId, chatId, completedPath);
            future.complete(completedPath);
            return;
        }

        int freshFileId = extractFileIdFromMessage(msg);
        int fileToDownload = freshFileId != 0 ? freshFileId : fallbackFileId;
        logger.info("Iniciando download do arquivo reidratado {} para mensagem {} no chat {}", fileToDownload, messageId, chatId);

        downloadFile(fileToDownload).whenComplete((path, err) -> {
            if (err != null) future.completeExceptionally(err);
            else future.complete(path);
        });
    }

    private int extractFileIdFromMessage(TdApi.Message msg) {
        if (msg == null || msg.content == null) return 0;
        if (msg.content instanceof TdApi.MessageVideo mv && mv.video != null && mv.video.video != null) {
            return mv.video.video.id;
        }
        if (msg.content instanceof TdApi.MessageDocument md && md.document != null && md.document.document != null) {
            return md.document.document.id;
        }
        if (msg.content instanceof TdApi.MessageAnimation ma && ma.animation != null && ma.animation.animation != null) {
            return ma.animation.animation.id;
        }
        return 0;
    }

    private String getCompletedLocalPathFromMessage(TdApi.Message msg) {
        if (msg == null || msg.content == null) return null;
        if (msg.content instanceof TdApi.MessageVideo mv && mv.video != null && mv.video.video != null) {
            TdApi.LocalFile local = mv.video.video.local;
            if (local != null && local.isDownloadingCompleted && local.path != null && !local.path.isBlank()) {
                return local.path;
            }
        }
        if (msg.content instanceof TdApi.MessageDocument md && md.document != null && md.document.document != null) {
            TdApi.LocalFile local = md.document.document.local;
            if (local != null && local.isDownloadingCompleted && local.path != null && !local.path.isBlank()) {
                return local.path;
            }
        }
        if (msg.content instanceof TdApi.MessageAnimation ma && ma.animation != null && ma.animation.animation != null) {
            TdApi.LocalFile local = ma.animation.animation.local;
            if (local != null && local.isDownloadingCompleted && local.path != null && !local.path.isBlank()) {
                return local.path;
            }
        }
        return null;
    }

    @Override
    public CompletableFuture<String> downloadFile(int telegramFileId) {
        if (!initialized || client == null) {
            CompletableFuture<String> f = new CompletableFuture<>();
            f.completeExceptionally(new AppException(ErrorCode.INTEGRATION_ERROR, "Cliente TDLib não inicializado"));
            return f;
        }

        CompletableFuture<String> future = new CompletableFuture<>();
        fileDownloadFutures.put(telegramFileId, future);

        // Prioridade 32 (máxima no TDLib) para streaming sob demanda e reprodução imediata
        client.send(new TdApi.DownloadFile(telegramFileId, 32, 0, 0, false))
                .whenComplete((file, error) -> {
                    if (error != null) {
                        logger.error("Erro ao solicitar download do arquivo TDLib {}:", telegramFileId, error);
                        future.completeExceptionally(new AppException(ErrorCode.INTEGRATION_ERROR, "Falha na solicitação de download: " + error.getMessage(), error));
                        fileDownloadFutures.remove(telegramFileId);
                    } else if (file != null && file.local != null && file.local.isDownloadingCompleted) {
                        logger.info("Arquivo TDLib {} já disponível localmente em: {}", telegramFileId, file.local.path);
                        future.complete(file.local.path);
                        fileDownloadFutures.remove(telegramFileId);
                    }
                });

        return future;
    }

    @Override
    public String fetchSyllabusText(long chatId) {
        if (!initialized || client == null) {
            return null;
        }

        try {
            // Busca mensagens de texto no chat com filtros textuais que caracterizam sumários
            for (String query : List.of("sumário", "sumario", "índice", "indice", "#F001", "#Material001")) {
                try {
                    TdApi.FoundChatMessages searchResult = client.send(new TdApi.SearchChatMessages(
                            chatId, null, query, null, 0, 0, 5, new TdApi.SearchMessagesFilterEmpty()
                    )).get(5, TimeUnit.SECONDS);

                    if (searchResult != null && searchResult.messages != null) {
                        for (TdApi.Message msg : searchResult.messages) {
                            String text = extractTextFromMessage(msg);
                            if (text != null && text.contains("=") && text.contains("#")) {
                                logger.info("Sumário encontrado com query '{}' no chat {}: {} caracteres", query, chatId, text.length());
                                return text;
                            }
                        }
                    }
                } catch (Exception e) {
                    logger.debug("Busca de sumário com query '{}' falhou no chat {}: {}", query, chatId, e.getMessage());
                }
            }
        } catch (Exception e) {
            logger.warn("Não foi possível localizar sumário para o chat {}: {}", chatId, e.getMessage());
        }

        return null;
    }

    private String extractTextFromMessage(TdApi.Message msg) {
        if (msg == null || msg.content == null) {
            return null;
        }
        if (msg.content instanceof TdApi.MessageText textMsg && textMsg.text != null) {
            return textMsg.text.text;
        }
        if (msg.content instanceof TdApi.MessageDocument docMsg && docMsg.caption != null) {
            return docMsg.caption.text;
        }
        if (msg.content instanceof TdApi.MessageVideo videoMsg && videoMsg.caption != null) {
            return videoMsg.caption.text;
        }
        return null;
    }

    @PreDestroy
    public synchronized void close() {
        if (client != null) {
            try {
                logger.info("Encerrando cliente TDLib...");
                client.sendClose();
            } catch (Exception e) {
                logger.warn("Erro ao fechar cliente TDLib: {}", e.getMessage());
            }
        }
    }

    private record ResolvedCredentials(int apiId, String apiHash) {}

    private ResolvedCredentials resolveCredentials() {
        if (configApiId > 0 && configApiHash != null && !configApiHash.isBlank()) {
            return new ResolvedCredentials(configApiId, configApiHash.trim());
        }

        String envId = System.getenv("TELEGRAM_API_ID");
        String envHash = System.getenv("TELEGRAM_API_HASH");
        if (envId != null && !envId.isBlank() && envHash != null && !envHash.isBlank()) {
            try {
                return new ResolvedCredentials(Integer.parseInt(envId.trim()), envHash.trim());
            } catch (NumberFormatException ignored) {}
        }

        for (String p : List.of(".env", "../.env", "poc/tdlib-spike/.env")) {
            File envFile = new File(p);
            if (envFile.exists()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(envFile))) {
                    String line;
                    String fileId = null;
                    String fileHash = null;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.startsWith("TELEGRAM_API_ID=")) {
                            fileId = line.substring("TELEGRAM_API_ID=".length()).trim();
                        } else if (line.startsWith("TELEGRAM_API_HASH=")) {
                            fileHash = line.substring("TELEGRAM_API_HASH=".length()).trim();
                        }
                    }
                    if (fileId != null && !fileId.isBlank() && fileHash != null && !fileHash.isBlank()) {
                        return new ResolvedCredentials(Integer.parseInt(fileId), fileHash);
                    }
                } catch (Exception ignored) {}
            }
        }

        return null;
    }
}
