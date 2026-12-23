package com.salik.dbbackup.service;
import com.salik.dbbackup.domain.BackupRequest;
import com.salik.dbbackup.domain.BackupResult;
import com.salik.dbbackup.storage.StorageBackend;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import org.springframework.stereotype.Service;





@Service
public class BackupService {

    private static final DateTimeFormatter FILE_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault());

    private final MysqlCommandBuilder mysqlCommandBuilder;
    private final RetentionService retentionService;
    private final StorageBackend storageBackend;

    public BackupService(
            MysqlCommandBuilder mysqlCommandBuilder,
            RetentionService retentionService,
            StorageBackend storageBackend) {
        this.mysqlCommandBuilder = mysqlCommandBuilder;
        this.retentionService = retentionService;
        this.storageBackend = storageBackend;
    }

    public BackupResult runBackup(BackupRequest request) {
        Instant start = Instant.now();
        String baseName = request.databaseName() + "-" + FILE_TIMESTAMP_FORMAT.format(start);
        String finalFileName = baseName + ".sql.gz";
        Path tempFile = request.outputdir().resolve(finalFileName + ".tmp");
        Path tempChecksumFile = request.outputdir().resolve(finalFileName + ".sha256.tmp");
        Path finalFile = request.outputdir().resolve(finalFileName);

        try {
            Files.createDirectories(request.outputdir());

            ProcessBuilder pb = mysqlCommandBuilder.buildDumpCommand(request);
            pb.redirectErrorStream(false);
            Process process = pb.start();

            // Drain stderr concurrently on a virtual thread to prevent pipe buffer deadlocks.
            ByteArrayOutputStream stderrBuffer = new ByteArrayOutputStream();
            Thread stderrThread = Thread.startVirtualThread(() -> {
                try (InputStream err = process.getErrorStream()) {
                    err.transferTo(stderrBuffer);
                } catch (IOException ignored) {
                }
            });

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream dumpIn = process.getInputStream();
                 OutputStream fileOut = Files.newOutputStream(tempFile);
                 DigestOutputStream digestOut = new DigestOutputStream(fileOut, digest);
                 GZIPOutputStream gzipOut = new GZIPOutputStream(digestOut)) {
                dumpIn.transferTo(gzipOut);
            }


            boolean finished = process.waitFor(10, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                stderrThread.join();
                cleanupTempFile(tempFile);
                return new BackupResult(false, null, 0, null,
                        Duration.between(start, Instant.now()),
                        "mysqldump timed out after 10 minutes");
            }
            stderrThread.join();
            Duration duration = Duration.between(start, Instant.now());
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                Files.deleteIfExists(tempFile);
                String stderr = stderrBuffer.toString(StandardCharsets.UTF_8).trim();
                String message = stderr.isEmpty()
                        ? "mysqldump exited with code " + exitCode
                        : "mysqldump exited with code " + exitCode + ": " + stderr;
                return new BackupResult(false, null, 0, null, duration, message);
            }

            long sizeBytes = Files.size(tempFile);
            storageBackend.store(tempFile, request.outputdir(), finalFileName);

            String sha256 = HexFormat.of().formatHex(digest.digest());
            Files.writeString(tempChecksumFile, sha256 + "  " + finalFileName + "\n");
            storageBackend.store(tempChecksumFile, request.outputdir(), finalFileName + ".sha256");

            retentionService.cleanupOldBackups(
                    request.outputdir(), request.databaseName(), request.retentionPeriodDays());
            return new BackupResult(true, finalFile, sizeBytes, sha256, duration, null);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cleanupTempFile(tempFile);
            cleanupTempFile(tempChecksumFile);
            return new BackupResult(false, null, 0, null, Duration.between(start, Instant.now()), e.getMessage());
        } catch (Exception e) {
            cleanupTempFile(tempFile);
            cleanupTempFile(tempChecksumFile);
            return new BackupResult(false, null, 0, null, Duration.between(start, Instant.now()), e.getMessage());
        }
    }

    private void cleanupTempFile(Path tempFile) {
        try {
            Files.deleteIfExists(tempFile);
        } catch (IOException ignored) {
        }
    }
}
