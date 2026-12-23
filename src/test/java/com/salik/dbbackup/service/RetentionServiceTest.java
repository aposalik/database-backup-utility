package com.salik.dbbackup.service;
import com.salik.dbbackup.storage.LocalStorageBackend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;



class RetentionServiceTest {
    private final RetentionService retentionService = new RetentionService(new LocalStorageBackend());

    @Test
    void cleanupOldBackups_deletesOnlyExpiredMatchingFiles(@TempDir Path tempDir) throws IOException {
        Path oldBackup = Files.createFile(tempDir.resolve("mydb-20200101-000000.sql.gz"));
        Path oldSidecar = Files.createFile(tempDir.resolve("mydb-20200101-000000.sql.gz.sha256"));
        Path freshBackup = Files.createFile(tempDir.resolve("mydb-20261208-000000.sql.gz"));
        Path otherDbOld = Files.createFile(tempDir.resolve("otherdb-20200101-000000.sql.gz"));

        FileTime tenDaysAgo = FileTime.from(Instant.now().minus(Duration.ofDays(10)));
        Files.setLastModifiedTime(oldBackup, tenDaysAgo);
        Files.setLastModifiedTime(otherDbOld, tenDaysAgo);

        int deleted = retentionService.cleanupOldBackups(tempDir, "mydb", 7);

        assertThat(deleted).isEqualTo(1);
        assertThat(oldBackup).doesNotExist();
        assertThat(oldSidecar).doesNotExist();
        assertThat(freshBackup).exists();
        assertThat(otherDbOld).exists();


    }
}


