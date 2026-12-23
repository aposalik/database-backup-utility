package com.salik.dbbackup.domain;

import java.time.Instant;

public record BackupSummary(
    
    String fileName,
    long sizeBytes,
    Instant lastModified,
    boolean hasChecksumFile

) {}