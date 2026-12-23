package com.salik.dbbackup.storage;

import com.salik.dbbackup.domain.BackupSummary;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageBackend implements StorageBackend {

    @Override
    public void store(Path sourceFile, Path destinationDir, String targetFileName) throws IOException {
        Files.createDirectories(destinationDir);
        Path targetFile = destinationDir.resolve(targetFileName);
        Files.move(sourceFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public InputStream openStream(Path directory, String fileName) throws IOException {
        return Files.newInputStream(directory.resolve(fileName));
    }

    @Override
    public boolean exists(Path directory, String fileName) {
        return Files.exists(directory.resolve(fileName));
    }

    @Override
    public List<BackupSummary> list(Path directory, String databaseName) {
        if (!Files.exists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".sql.gz"))
                    .filter(p -> databaseName == null || databaseName.isBlank()
                            || p.getFileName().toString().startsWith(databaseName + "-"))
                    .map(p -> {
                        try {
                            return new BackupSummary(
                                    p.getFileName().toString(),
                                    Files.size(p),
                                    Files.getLastModifiedTime(p).toInstant(),
                                    Files.exists(Path.of(p + ".sha256")));
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    })
                    .sorted(Comparator.comparing(BackupSummary::lastModified).reversed())
                    .toList();
        } catch (IOException e) {
            throw new RuntimeException("Failed to list backup directory: " + directory, e);
        }
    }

    @Override
    public boolean delete(Path directory, String fileName) throws IOException {
        return Files.deleteIfExists(directory.resolve(fileName));
    }
}
