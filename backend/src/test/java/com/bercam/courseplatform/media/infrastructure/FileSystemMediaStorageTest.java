package com.bercam.courseplatform.media.infrastructure;

import com.bercam.courseplatform.shared.error.AppException;
import com.bercam.courseplatform.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileSystemMediaStorageTest {

    @TempDir
    Path tempDir;

    private FileSystemMediaStorage storage;

    @BeforeEach
    void setUp() {
        storage = new FileSystemMediaStorage(tempDir.toString());
        storage.init();
    }

    @Test
    @DisplayName("Deve armazenar e ler arquivo com atomic move")
    void shouldStoreAndReadFile() throws Exception {
        String content = "Hello Video World 1234567890";
        Path sourceFile = tempDir.resolve("source.mp4");
        Files.writeString(sourceFile, content);

        String key = "course-1/lesson-10.mp4";
        storage.storeAtomic(key, sourceFile);

        assertThat(storage.exists(key)).isTrue();
        assertThat(storage.size(key)).isEqualTo(content.length());

        // Leitura com seek (offset 6, length 5 => "Video")
        try (InputStream stream = storage.openStream(key, 6, 5)) {
            byte[] bytes = stream.readAllBytes();
            assertThat(new String(bytes, StandardCharsets.UTF_8)).isEqualTo("Video");
        }
    }

    @Test
    @DisplayName("Deve armazenar via InputStream")
    void shouldStoreViaInputStream() throws Exception {
        String content = "Streaming Data Test";
        String key = "course-2/video.mp4";

        storage.store(key, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));

        assertThat(storage.exists(key)).isTrue();
        assertThat(storage.size(key)).isEqualTo(content.length());
    }

    @Test
    @DisplayName("Deve bloquear tentativa de Path Traversal")
    void shouldBlockPathTraversal() {
        assertThatThrownBy(() -> storage.resolvePath("../secret.txt"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);

        assertThatThrownBy(() -> storage.resolvePath("/etc/passwd"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }
}
