package com.bercam.courseplatform.media.infrastructure;

import com.bercam.courseplatform.media.domain.port.MediaStorage;
import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.UUID;

@Component
public class FileSystemMediaStorage implements MediaStorage {

    private static final Logger logger = LoggerFactory.getLogger(FileSystemMediaStorage.class);

    private final Path baseStorageDir;

    public FileSystemMediaStorage(@Value("${app.media.storage-path:./media-storage}") String storagePathStr) {
        this.baseStorageDir = Paths.get(storagePathStr).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(baseStorageDir);
            logger.info("FileSystemMediaStorage inicializado no diretório: {}", baseStorageDir);
        } catch (IOException e) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao criar diretório de armazenamento de mídia: " + baseStorageDir, e);
        }
    }

    @Override
    public Path resolvePath(String storageKey) {
        validateStorageKey(storageKey);
        Path resolved = baseStorageDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(baseStorageDir)) {
            throw new AppException(ErrorCode.INVALID_REQUEST, "Tentativa inválida de navegação de diretório (Path Traversal detectado)");
        }
        return resolved;
    }

    @Override
    public boolean exists(String storageKey) {
        Path path = resolvePath(storageKey);
        return Files.isRegularFile(path);
    }

    @Override
    public long size(String storageKey) {
        Path path = resolvePath(storageKey);
        try {
            if (!Files.exists(path)) {
                throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Arquivo de mídia não encontrado: " + storageKey);
            }
            return Files.size(path);
        } catch (IOException e) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao verificar tamanho da mídia: " + storageKey, e);
        }
    }

    @Override
    public InputStream openStream(String storageKey, long offset, long length) {
        Path path = resolvePath(storageKey);
        try {
            FileChannel channel = FileChannel.open(path, StandardOpenOption.READ);
            channel.position(offset);
            InputStream rawStream = Channels.newInputStream(channel);
            return new BoundedInputStream(rawStream, length, channel);
        } catch (IOException e) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao abrir stream de mídia: " + storageKey, e);
        }
    }

    @Override
    public void store(String storageKey, InputStream inputStream) {
        Path targetPath = resolvePath(storageKey);
        Path tempPath = targetPath.resolveSibling(targetPath.getFileName().toString() + ".tmp-" + UUID.randomUUID());

        try {
            Files.createDirectories(targetPath.getParent());
            try (OutputStream out = Files.newOutputStream(tempPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                inputStream.transferTo(out);
            }
            Files.move(tempPath, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            logger.info("Mídia armazenada com sucesso: {}", storageKey);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tempPath);
            } catch (IOException ignored) {}
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao armazenar arquivo de mídia: " + storageKey, e);
        }
    }

    @Override
    public void storeAtomic(String storageKey, Path sourceFile) {
        Path targetPath = resolvePath(storageKey);
        Path tempPath = targetPath.resolveSibling(targetPath.getFileName().toString() + ".tmp-" + UUID.randomUUID());

        try {
            Files.createDirectories(targetPath.getParent());
            Files.copy(sourceFile, tempPath, StandardCopyOption.REPLACE_EXISTING);
            Files.move(tempPath, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            logger.info("Arquivo de mídia movido atomicamente para: {}", storageKey);
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tempPath);
            } catch (IOException ignored) {}
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao mover arquivo atômico de mídia: " + storageKey, e);
        }
    }

    @Override
    public void delete(String storageKey) {
        Path path = resolvePath(storageKey);
        try {
            Files.deleteIfExists(path);
            logger.info("Mídia removida: {}", storageKey);
        } catch (IOException e) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, "Falha ao remover arquivo de mídia: " + storageKey, e);
        }
    }

    private void validateStorageKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new AppException(ErrorCode.INVALID_OPERATION, "Storage key não pode ser nula ou vazia");
        }
        if (storageKey.contains("..") || storageKey.startsWith("/") || storageKey.startsWith("\\")) {
            throw new AppException(ErrorCode.INVALID_REQUEST, "Storage key inválida: " + storageKey);
        }
    }

    private static class BoundedInputStream extends InputStream {
        private final InputStream delegate;
        private final long maxBytes;
        private final FileChannel channel;
        private long bytesRead = 0;

        public BoundedInputStream(InputStream delegate, long maxBytes, FileChannel channel) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
            this.channel = channel;
        }

        @Override
        public int read() throws IOException {
            if (bytesRead >= maxBytes) {
                return -1;
            }
            int b = delegate.read();
            if (b != -1) {
                bytesRead++;
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (bytesRead >= maxBytes) {
                return -1;
            }
            long remaining = maxBytes - bytesRead;
            int toRead = (int) Math.min(len, remaining);
            int count = delegate.read(b, off, toRead);
            if (count != -1) {
                bytesRead += count;
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            try {
                delegate.close();
            } finally {
                if (channel != null && channel.isOpen()) {
                    channel.close();
                }
            }
        }
    }
}
