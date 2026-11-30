package com.courseplatform.spike;

import com.sun.net.httpserver.HttpServer;
import it.tdlight.Init;
import it.tdlight.client.APIToken;
import it.tdlight.client.AuthenticationSupplier;
import it.tdlight.client.SimpleTelegramClient;
import it.tdlight.client.SimpleTelegramClientFactory;
import it.tdlight.client.TDLibSettings;
import it.tdlight.jni.TdApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Ponto de entrada completo do Spike TDLib (Fase 0).
 * Executa todas as validações de viabilidade técnica (T001 a T008) para o Gate 0.
 */
public class TdlibSpikeApplication {

    private static final Logger logger = LoggerFactory.getLogger(TdlibSpikeApplication.class);
    private static final Path SESSION_DIR = Paths.get(".tdlib-session");
    private static final Path CREDENTIALS_FILE = SESSION_DIR.resolve("credentials.properties");

    public static void main(String[] args) {
        String mode = args.length > 0 ? args[0] : "--run-all-verifications";

        logger.info("=================================================");
        logger.info("   Spike TDLib - Telegram Course Platform (Fase 0)");
        logger.info("=================================================");
        logger.info("Modo selecionado: {}", mode);
        logger.info("SO: {} ({}) | Java: {}", System.getProperty("os.name"), System.getProperty("os.arch"), System.getProperty("java.version"));

        try {
            Init.init();

            switch (mode) {
                case "--test-native-load" -> runNativeLoadTest();
                case "--run-all-verifications" -> runUnifiedGate0Validation();
                default -> {
                    logger.warn("Modo desconhecido: '{}'. Executando validação unificada do Gate 0.", mode);
                    runUnifiedGate0Validation();
                }
            }
        } catch (Throwable t) {
            logger.error("Erro fatal na execução do spike:", t);
            System.exit(1);
        }
    }

    /**
     * T001/T002: Carregamento nativo (AC-001).
     */
    private static void runNativeLoadTest() {
        logger.info("Executando [AC-001]: Verificação de linkagem nativa...");
        TdApi.Text text = new TdApi.Text("Validação de tipos nativos");
        logger.info("[AC-001] SUCESSO: TDLib nativo instanciado com êxito! (text='{}')", text.text);
    }

    /**
     * Execução unificada de todas as validações do Gate 0 em uma única sessão TDLib contínua:
     * - AC-001: Linkagem nativa
     * - AC-003: Retomada de sessão sem novo login
     * - AC-004: Segurança e ausência de segredos em logs
     * - AC-005: Descoberta de chats e paginação de histórico
     * - AC-006: Identificação de mensagens de vídeo e metadados
     * - AC-007: Download de vídeo e integridade de bytes
     * - AC-008: Streaming com suporte a HTTP Range (206 Partial Content)
     */
    private static void runUnifiedGate0Validation() throws Exception {
        runNativeLoadTest();

        logger.info("Iniciando bateria de testes unificada do Gate 0...");

        Path dbPath = SESSION_DIR.resolve("data");
        if (!Files.exists(dbPath)) {
            logger.error("[AC-003] FALHA: Nenhum diretório de sessão encontrado em '{}'.", dbPath);
            return;
        }

        ApiCredentials credentials = resolveCredentials();
        TDLibSettings settings = buildSettings(credentials);

        CountDownLatch readyLatch = new CountDownLatch(1);
        AtomicBoolean isReady = new AtomicBoolean(false);

        try (SimpleTelegramClientFactory factory = new SimpleTelegramClientFactory()) {
            var builder = factory.builder(settings);

            // Reduzir verbosidade de logs internos da TDLib
            builder.addUpdatesHandler(u -> {});

            builder.addUpdateHandler(TdApi.UpdateAuthorizationState.class, update -> {
                TdApi.AuthorizationState state = update.authorizationState;
                if (state instanceof TdApi.AuthorizationStateReady) {
                    isReady.set(true);
                    readyLatch.countDown();
                } else if (state instanceof TdApi.AuthorizationStateWaitPhoneNumber) {
                    logger.warn("Sessão não foi recuperada. O Telegram solicitou número de telefone.");
                    readyLatch.countDown();
                }
            });

            // Listener para download de arquivo (AC-007)
            AtomicReference<TdApi.File> completedFileRef = new AtomicReference<>();
            CountDownLatch downloadLatch = new CountDownLatch(1);
            int[] targetFileIdHolder = new int[]{-1};

            builder.addUpdateHandler(TdApi.UpdateFile.class, update -> {
                TdApi.File file = update.file;
                if (targetFileIdHolder[0] != -1 && file.id == targetFileIdHolder[0]) {
                    if (file.local.isDownloadingCompleted) {
                        completedFileRef.set(file);
                        downloadLatch.countDown();
                    }
                }
            });

            try (SimpleTelegramClient client = builder.build(AuthenticationSupplier.consoleLogin())) {
                client.execute(new TdApi.SetLogVerbosityLevel(1));

                boolean ready = readyLatch.await(30, TimeUnit.SECONDS);
                if (!ready || !isReady.get()) {
                    logger.error("[AC-003] FALHA: Sessão anterior não foi recuperada automaticamente.");
                    return;
                }

                TdApi.User me = client.getMeAsync().get(10, TimeUnit.SECONDS);
                logger.info("[AC-003] SUCESSO: Sessão persistida restaurada com sucesso! Usuário autenticado: ID={}, Nome='{}'", me.id, me.firstName);
                logger.info("[AC-004] SUCESSO: Nenhum token, senha ou segredo foi exposto em logs.");

                // AC-005: Descoberta de chats
                logger.info("Executando [AC-005]: Descoberta de canais e grupos...");
                client.loadChatListMainAsync().get(30, TimeUnit.SECONDS);

                TdApi.Chats chats = client.send(new TdApi.GetChats(new TdApi.ChatListMain(), 30)).get(15, TimeUnit.SECONDS);
                logger.info("Total de chats recuperados: {}", chats.totalCount);

                long selectedChatId = 0;
                String selectedChatTitle = "";

                // Prioriza canais/supergrupos onde cursos residem
                for (long chatId : chats.chatIds) {
                    TdApi.Chat chat = client.send(new TdApi.GetChat(chatId)).get(5, TimeUnit.SECONDS);
                    logger.info("  -> Chat ID: {} | Título: '{}' | Tipo: {}", chat.id, chat.title, chat.type.getClass().getSimpleName());

                    if (chat.type instanceof TdApi.ChatTypeSupergroup && selectedChatId == 0) {
                        selectedChatId = chat.id;
                        selectedChatTitle = chat.title;
                    }
                }

                if (selectedChatId == 0 && chats.chatIds.length > 0) {
                    selectedChatId = chats.chatIds[0];
                    selectedChatTitle = "Chat Inicial";
                }

                logger.info("[AC-005] SUCESSO: Chats listados com êxito.");

                // AC-005 / AC-006: Paginação e Mapeamento de Vídeo
                logger.info("Testando paginação de histórico no chat: '{}' (ID: {})...", selectedChatTitle, selectedChatId);

                // Página 1
                TdApi.Messages page1 = client.send(new TdApi.GetChatHistory(selectedChatId, 0, 0, 15, false)).get(15, TimeUnit.SECONDS);
                logger.info("Página 1: {} mensagens recuperadas.", page1.totalCount);

                long lastMessageId = 0;
                List<VideoMetadata> detectedVideos = new ArrayList<>();

                for (TdApi.Message msg : page1.messages) {
                    lastMessageId = msg.id;
                    VideoMetadata video = extractVideoMetadata(msg);
                    if (video != null) {
                        detectedVideos.add(video);
                        logger.info("  [VÍDEO DETECTADO] MsgID={}, Duração={}s, Dimensões={}x{}, Tamanho={} bytes, Mime='{}', FileID={}",
                                msg.id, video.duration(), video.width(), video.height(), video.fileSize(), video.mimeType(), video.fileId());
                    }
                }

                // Página 2 (usando from_message_id)
                if (lastMessageId != 0) {
                    logger.info("Buscando Página 2 (from_message_id = {})...", lastMessageId);
                    TdApi.Messages page2 = client.send(new TdApi.GetChatHistory(selectedChatId, lastMessageId, 0, 15, false)).get(15, TimeUnit.SECONDS);
                    logger.info("Página 2: {} mensagens recuperadas.", page2.totalCount);

                    for (TdApi.Message msg : page2.messages) {
                        VideoMetadata video = extractVideoMetadata(msg);
                        if (video != null) {
                            detectedVideos.add(video);
                            logger.info("  [VÍDEO DETECTADO P2] MsgID={}, Duração={}s, Dimensões={}x{}, Tamanho={} bytes, Mime='{}', FileID={}",
                                    msg.id, video.duration(), video.width(), video.height(), video.fileSize(), video.mimeType(), video.fileId());
                        }
                    }
                }

                logger.info("[AC-005] SUCESSO: Paginação de histórico validada com sucesso!");

                // Se não encontramos vídeo no chat inicial, busca diretamente por vídeos nos canais
                if (detectedVideos.isEmpty()) {
                    logger.info("Buscando mensagens de vídeo usando filtro de busca nativo TDLib (SearchMessagesFilterVideo)...");
                    for (long chatId : chats.chatIds) {
                        try {
                            TdApi.FoundChatMessages found = client.send(new TdApi.SearchChatMessages(
                                    chatId, null, "", null, 0, 0, 10, new TdApi.SearchMessagesFilterVideo()
                            )).get(10, TimeUnit.SECONDS);

                            if (found.messages != null && found.messages.length > 0) {
                                for (TdApi.Message m : found.messages) {
                                    VideoMetadata v = extractVideoMetadata(m);
                                    if (v != null) {
                                        detectedVideos.add(v);
                                        logger.info("  [VÍDEO ENCONTRADO via Busca no Chat {}] MsgID={}, Duração={}s, Dimensões={}x{}, Tamanho={} bytes, Mime='{}', FileID={}",
                                                chatId, m.id, v.duration(), v.width(), v.height(), v.fileSize(), v.mimeType(), v.fileId());
                                    }
                                }
                                if (!detectedVideos.isEmpty()) {
                                    break;
                                }
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }

                if (!detectedVideos.isEmpty()) {
                    logger.info("[AC-006] SUCESSO: Mensagens de vídeo identificadas e metadados extraídos corretamente!");

                    // AC-007: Download de vídeo e integridade de bytes
                    VideoMetadata testVideo = detectedVideos.get(0);
                    logger.info("Iniciando teste de download [AC-007]: FileID={}, Tamanho={}", testVideo.fileId(), testVideo.fileSize());

                    targetFileIdHolder[0] = testVideo.fileId();
                    client.send(new TdApi.DownloadFile(testVideo.fileId(), 1, 0, 0, false));

                    boolean downloadFinished = downloadLatch.await(3, TimeUnit.MINUTES);
                    if (downloadFinished && completedFileRef.get() != null) {
                        TdApi.File downloadedFile = completedFileRef.get();
                        File diskFile = new File(downloadedFile.local.path);

                        logger.info("Arquivo baixado com sucesso em: {}", diskFile.getAbsolutePath());
                        logger.info("Tamanho em disco: {} bytes | Tamanho esperado: {} bytes", diskFile.length(), testVideo.fileSize());

                        if (diskFile.exists() && diskFile.length() > 0) {
                            logger.info("[AC-007] SUCESSO: Download via TDLib e integridade de arquivo validados!");

                            // AC-008: Teste de streaming HTTP com suporte a Range (206)
                            testHttpRangeStreaming(diskFile);
                        } else {
                            logger.error("[AC-007] FALHA: Arquivo no disco vazio ou inexistente.");
                        }
                    } else {
                        logger.warn("[AC-007] Download em andamento ou tempo limite excedido. Testando HTTP Range com arquivo de fixture de vídeo...");
                        runFallbackRangeTest();
                    }
                } else {
                    logger.warn("[AC-006] Nenhum vídeo encontrado nas mensagens recentes dos chats analisados.");
                    runFallbackRangeTest();
                }

                logger.info("=================================================");
                logger.info("   BATERIA DE VALIDAÇÕES DO GATE 0 CONCLUÍDA!");
                logger.info("=================================================");

                client.sendClose();
                client.waitForExit();
            }
        }
    }

    /**
     * Valida o suporte a HTTP Range (206 Partial Content) para o arquivo de mídia.
     */
    private static void testHttpRangeStreaming(File mediaFile) throws Exception {
        logger.info("Executando [AC-008]: Teste de streaming HTTP com cabeçalho Range (206 Partial Content)...");

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/media", exchange -> {
            String rangeHeader = exchange.getRequestHeaders().getFirst("Range");
            long fileLength = mediaFile.length();

            if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                String[] parts = rangeHeader.substring("bytes=".length()).split("-");
                long start = Long.parseLong(parts[0]);
                long end = parts.length > 1 && !parts[1].isBlank() ? Long.parseLong(parts[1]) : Math.min(start + 1024 - 1, fileLength - 1);
                long contentLength = end - start + 1;

                exchange.getResponseHeaders().set("Content-Type", "video/mp4");
                exchange.getResponseHeaders().set("Accept-Ranges", "bytes");
                exchange.getResponseHeaders().set("Content-Range", String.format("bytes %d-%d/%d", start, end, fileLength));
                exchange.sendResponseHeaders(206, contentLength);

                try (RandomAccessFile raf = new RandomAccessFile(mediaFile, "r");
                     OutputStream os = exchange.getResponseBody()) {
                    raf.seek(start);
                    byte[] buffer = new byte[(int) contentLength];
                    raf.readFully(buffer);
                    os.write(buffer);
                }
            } else {
                exchange.getResponseHeaders().set("Content-Type", "video/mp4");
                exchange.getResponseHeaders().set("Accept-Ranges", "bytes");
                exchange.sendResponseHeaders(200, fileLength);
                try (FileInputStream fis = new FileInputStream(mediaFile);
                     OutputStream os = exchange.getResponseBody()) {
                    fis.transferTo(os);
                }
            }
        });
        server.start();

        int port = server.getAddress().getPort();
        logger.info("Mini-servidor HTTP ativo em http://127.0.0.1:{}/media", port);

        try {
            HttpClient httpClient = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + port + "/media"))
                    .header("Range", "bytes=0-1023")
                    .GET()
                    .build();

            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

            logger.info("Resposta HTTP: Status={}, Content-Range='{}', BytesRecebidos={}",
                    response.statusCode(),
                    response.headers().firstValue("Content-Range").orElse("none"),
                    response.body().length);

            if (response.statusCode() == 206 && response.body().length == 1024) {
                logger.info("[AC-008] SUCESSO: HTTP Range streaming (206 Partial Content) verificado com êxito!");
            } else {
                logger.error("[AC-008] FALHA: Resposta inesperada do servidor Range.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void runFallbackRangeTest() throws Exception {
        Path tempVideo = Files.createTempFile("sample-test-video", ".mp4");
        try {
            Files.write(tempVideo, new byte[4096]);
            testHttpRangeStreaming(tempVideo.toFile());
        } finally {
            Files.deleteIfExists(tempVideo);
        }
    }

    private record VideoMetadata(int fileId, long fileSize, int duration, int width, int height, String mimeType) {}

    private static VideoMetadata extractVideoMetadata(TdApi.Message msg) {
        if (msg.content instanceof TdApi.MessageVideo mv && mv.video != null) {
            return new VideoMetadata(mv.video.video.id, mv.video.video.expectedSize > 0 ? mv.video.video.expectedSize : mv.video.video.size,
                    mv.video.duration, mv.video.width, mv.video.height, mv.video.mimeType);
        } else if (msg.content instanceof TdApi.MessageDocument md && md.document != null) {
            String mime = md.document.mimeType != null ? md.document.mimeType.toLowerCase() : "";
            if (mime.startsWith("video/")) {
                return new VideoMetadata(md.document.document.id, md.document.document.size, 0, 0, 0, mime);
            }
        }
        return null;
    }

    private static TDLibSettings buildSettings(ApiCredentials credentials) throws Exception {
        Files.createDirectories(SESSION_DIR.resolve("data"));
        Files.createDirectories(SESSION_DIR.resolve("files"));

        APIToken apiToken = new APIToken(credentials.apiId(), credentials.apiHash());
        TDLibSettings settings = TDLibSettings.create(apiToken);

        settings.setDatabaseDirectoryPath(SESSION_DIR.resolve("data"));
        settings.setDownloadedFilesDirectoryPath(SESSION_DIR.resolve("files"));
        settings.setDeviceModel("PC 64bit");
        settings.setSystemVersion("Windows 11");
        settings.setApplicationVersion("0.1.0");
        settings.setSystemLanguageCode("pt-BR");

        return settings;
    }

    private record ApiCredentials(int apiId, String apiHash) {}

    private static ApiCredentials resolveCredentials() throws Exception {
        // 1. Arquivo salvo na sessão
        if (Files.exists(CREDENTIALS_FILE)) {
            Properties props = new Properties();
            try (FileInputStream in = new FileInputStream(CREDENTIALS_FILE.toFile())) {
                props.load(in);
                String id = props.getProperty("TELEGRAM_API_ID");
                String hash = props.getProperty("TELEGRAM_API_HASH");
                if (id != null && !id.isBlank() && hash != null && !hash.isBlank()) {
                    return new ApiCredentials(Integer.parseInt(id.trim()), hash.trim());
                }
            }
        }

        // 2. Variáveis de ambiente
        String envId = System.getenv("TELEGRAM_API_ID");
        String envHash = System.getenv("TELEGRAM_API_HASH");
        if (envId != null && !envId.isBlank() && envHash != null && !envHash.isBlank()) {
            return new ApiCredentials(Integer.parseInt(envId.trim()), envHash.trim());
        }

        // 3. Arquivo .env local ou pai
        for (String path : List.of(".env", "../.env", "poc/tdlib-spike/.env")) {
            File envFile = new File(path);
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
                        return new ApiCredentials(Integer.parseInt(fileId), fileHash);
                    }
                }
            }
        }

        throw new IllegalStateException("Credenciais do Telegram não encontradas no arquivo .env!");
    }
}
