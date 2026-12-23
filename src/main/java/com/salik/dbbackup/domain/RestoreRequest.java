package com.salik.dbbackup.domain;

import java.nio.file.Path;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RestoreRequest(
    @NotBlank String databaseName,
    @NotBlank String host,
    @NotNull @Min(1) @Max(65535) Integer port,
    @NotBlank String username, String password,
    @NotNull Path backupFile
) {}
