package com.salik.dbbackup.domain;
import java.nio.file.Path;
import java.time.Duration;




public record BackupResult(
    boolean success,
    Path outputFile,
    long sizeBytes,
    String sha256,
    Duration duration,
    String errorMessage
) {


    
}