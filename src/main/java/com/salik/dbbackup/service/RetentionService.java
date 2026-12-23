package com.salik.dbbackup.service;

import com.salik.dbbackup.domain.BackupSummary;
import com.salik.dbbackup.storage.StorageBackend;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RetentionService {

    private final StorageBackend storageBackend;

    public RetentionService(StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
    }

    public int cleanupOldBackups(Path outputDir, String databaseName, int retentionDays) {
        Instant cutoffTime = Instant.now().minus(Duration.ofDays(retentionDays));
        int deletedCount = 0;

        List<BackupSummary> backups = storageBackend.list(outputDir, databaseName);
        for (BackupSummary backup : backups) {
            if (backup.lastModified().isBefore(cutoffTime)) {
                try {
                    if (storageBackend.delete(outputDir, backup.fileName())) {
                        storageBackend.delete(outputDir, backup.fileName() + ".sha256");
                        deletedCount++;
                    }
                } catch (IOException e) {
                    throw new RuntimeException("Failed to delete expired backup: " + backup.fileName(), e);
                }
            }
        }

        return deletedCount;
    }
}
