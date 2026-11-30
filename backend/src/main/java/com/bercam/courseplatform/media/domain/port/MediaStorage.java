package com.bercam.courseplatform.media.domain.port;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Porta de abstração para o armazenamento e recuperação de mídias de aulas.
 */
public interface MediaStorage {

    Path resolvePath(String storageKey);

    boolean exists(String storageKey);

    long size(String storageKey);

    InputStream openStream(String storageKey, long offset, long length);

    void store(String storageKey, InputStream inputStream);

    void storeAtomic(String storageKey, Path sourceFile);

    void delete(String storageKey);
}
