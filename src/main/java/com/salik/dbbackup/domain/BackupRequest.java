package com.salik.dbbackup.domain;
import java.nio.file.Path;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;





public record BackupRequest(

    @NotBlank(message = "Database name is required")
    String databaseName,

    @NotBlank(message = "Host is required")
    String host,

    @NotBlank(message = "Username is required")
    String username,

    String password,

    @NotNull(message = "Backup type is required")
    BackupType backupType,

    @NotNull(message = "Port is required")
    @Min(value = 1, message = "Port must be between 1 and 65535")
    @Max(value = 65535, message = "Port must be between 1 and 65535")
    Integer port,

    @NotNull(message = "Output directory is required")
    Path outputdir,

    @NotNull(message = "Retention period is required")
    @Min(value = 1, message = "Retention period must be at least 1 day")
    @Max(value = 365, message = "Retention period must be at most 365 days")
    Integer retentionPeriodDays
) {
}
