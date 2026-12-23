package com.salik.dbbackup.service;

import com.salik.dbbackup.domain.BackupResult;
import com.salik.dbbackup.domain.BackupSummary;
import com.salik.dbbackup.storage.StorageBackend;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.springframework.stereotype.Service;

@Service
public class BackupCatalogService {

    private final StorageBackend storageBackend;

    public BackupCatalogService(StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
    }

    public List<BackupSummary> listBackups(Path outputDir, String databaseName) {
        return storageBackend.list(outputDir, databaseName);
    }

    public BackupResult verifyBackup(Path backupFile) {
        Path dir = backupFile.getParent() != null ? backupFile.getParent() : Path.of(".");
        String fileName = backupFile.getFileName().toString();

        if (!storageBackend.exists(dir, fileName)) {
            return new BackupResult(false, null, 0, null, Duration.ZERO, "Missing backup file");
        }
        String sha256FileName = fileName + ".sha256";
        if (!storageBackend.exists(dir, sha256FileName)) {
            return new BackupResult(false, null, 0, null, Duration.ZERO, "Missing .sha256 sidecar file");
        }

        try {
            String expectedSha256;
            try (InputStream shaIn = storageBackend.openStream(dir, sha256FileName)) {
                expectedSha256 = new String(shaIn.readAllBytes(), StandardCharsets.UTF_8)
                        .trim()
                        .split("\\s+")[0];
            }

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream fileIn = storageBackend.openStream(dir, fileName);
                 DigestInputStream digestIn = new DigestInputStream(fileIn, digest);
                 GZIPInputStream gzipIn = new GZIPInputStream(digestIn)) {
                gzipIn.transferTo(OutputStream.nullOutputStream());
            }

            String actualSha256 = HexFormat.of().formatHex(digest.digest());
            if (actualSha256.equalsIgnoreCase(expectedSha256)) {
                long size = Files.exists(backupFile) ? Files.size(backupFile) : 0;
                return new BackupResult(true, backupFile, size, actualSha256, Duration.ZERO, null);
            } else {
                return new BackupResult(false, backupFile, 0, null, Duration.ZERO, "Checksum mismatch");
            }
        } catch (Exception e) {
            return new BackupResult(false, null, 0, null, Duration.ZERO, e.getMessage());
        }
    }
}
