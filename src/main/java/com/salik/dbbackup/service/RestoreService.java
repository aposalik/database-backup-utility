package com.salik.dbbackup.service;

import com.salik.dbbackup.domain.BackupResult;
import com.salik.dbbackup.domain.RestoreRequest;
import com.salik.dbbackup.storage.StorageBackend;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import org.springframework.stereotype.Service;

@Service
public class RestoreService {
    private final MysqlCommandBuilder commandBuilder;
    private final StorageBackend storageBackend;

    public RestoreService(MysqlCommandBuilder commandBuilder, StorageBackend storageBackend) {
        this.commandBuilder = commandBuilder;
        this.storageBackend = storageBackend;
    }

    public BackupResult runRestore(RestoreRequest request) {
        Instant start = Instant.now();
        Path dir = request.backupFile().getParent() != null ? request.backupFile().getParent() : Path.of(".");
        String fileName = request.backupFile().getFileName().toString();

        if (!storageBackend.exists(dir, fileName)) {
            return new BackupResult(false, request.backupFile(), 0, null,
                    Duration.between(start, Instant.now()),
                    "Backup file not found: " + request.backupFile());
        }

        try {
            Process process = commandBuilder.buildRestoreCommand(request).start();

            StringBuilder stderr = new StringBuilder();
            Thread stderrThread = Thread.startVirtualThread(() -> {
                try (InputStream err = process.getErrorStream()) {
                    stderr.append(new String(err.readAllBytes(), StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                }
            });

            try (InputStream fileIn = storageBackend.openStream(dir, fileName);
                 GZIPInputStream gzipIn = new GZIPInputStream(fileIn);
                 OutputStream mysqlStdin = process.getOutputStream()) {
                gzipIn.transferTo(mysqlStdin);
            }

            boolean finished = process.waitFor(10, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                stderrThread.join();
                return new BackupResult(false, request.backupFile(), 0, null,
                        Duration.between(start, Instant.now()),
                        "mysql timed out after 10 minutes");
            }
            int exitCode = process.exitValue();
            stderrThread.join();
            Duration duration = Duration.between(start, Instant.now());

            if (exitCode != 0) {
                return new BackupResult(false, request.backupFile(), 0, null,
                        duration, "mysql exited with code " + exitCode + ": " + stderr);
            }

            long size = Files.exists(request.backupFile()) ? Files.size(request.backupFile()) : 0;
            return new BackupResult(true, request.backupFile(), size, null, duration, null);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Duration duration = Duration.between(start, Instant.now());
            return new BackupResult(false, request.backupFile(), 0, null,
                    duration, e.getMessage());
        } catch (Exception e) {
            Duration duration = Duration.between(start, Instant.now());
            return new BackupResult(false, request.backupFile(), 0, null,
                    duration, e.getMessage());
        }
    }
}
