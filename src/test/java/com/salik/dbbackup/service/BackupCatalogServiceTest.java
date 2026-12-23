package com.salik.dbbackup.service;
import com.salik.dbbackup.domain.BackupResult;
import com.salik.dbbackup.storage.LocalStorageBackend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class BackupCatalogServiceTest {
    private final BackupCatalogService catalogService = new BackupCatalogService(new LocalStorageBackend());

    @Test
    void verifyBackup_passesForValidFile_andFailsWhenCorrupted(@TempDir Path tempDir) throws Exception {
        // 1. Create a real .sql.gz file in tempDir
        Path gzFile = tempDir.resolve("mydb-20261209-000000.sql.gz");
        try (OutputStream fileOut = Files.newOutputStream(gzFile);
             GZIPOutputStream gzipOut = new GZIPOutputStream(fileOut)) {
            gzipOut.write("SELECT 1;".getBytes(StandardCharsets.UTF_8));
        }

        // 2. Compute its real SHA-256 and write the .sha256 sidecar file
        byte[] gzBytes = Files.readAllBytes(gzFile);
        String sha256 = HexFormat.of().formatHex(

        MessageDigest.getInstance("SHA-256").digest(gzBytes));
        Path sha256File = tempDir.resolve("mydb-20261209-000000.sql.gz.sha256");
        Files.writeString(sha256File, sha256 + "  " + gzFile.getFileName());

        // 3. Verify valid backup -> should pass
        BackupResult validResult = catalogService.verifyBackup(gzFile);
        assertThat(validResult.success()).isTrue();

        // 4. Corrupt the .sql.gz file by appending garbage bytes
        Files.write(gzFile, "corrupted".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);

        // 5. Verify corrupted backup -> should fail
        BackupResult corruptedResult = catalogService.verifyBackup(gzFile);
        assertThat(corruptedResult.success()).isFalse();
    }
}
