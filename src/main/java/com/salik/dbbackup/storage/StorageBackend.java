package com.salik.dbbackup.storage;

import com.salik.dbbackup.domain.BackupSummary;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

public interface StorageBackend {

    void store(Path sourceFile, Path destinationDir, String targetFileName) throws IOException;

    InputStream openStream(Path directory, String fileName) throws IOException;

    boolean exists(Path directory, String fileName);

    List<BackupSummary> list(Path directory, String databaseName);

    boolean delete(Path directory, String fileName) throws IOException;
}
