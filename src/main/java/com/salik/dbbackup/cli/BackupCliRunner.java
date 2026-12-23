package com.salik.dbbackup.cli;

import com.salik.dbbackup.domain.BackupRequest;
import com.salik.dbbackup.domain.BackupResult;
import com.salik.dbbackup.domain.BackupType;
import com.salik.dbbackup.domain.RestoreRequest;
import com.salik.dbbackup.service.BackupCatalogService;
import com.salik.dbbackup.service.BackupService;
import com.salik.dbbackup.service.RestoreService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

@Component
public class BackupCliRunner implements ApplicationRunner, ExitCodeGenerator {
    private final BackupService backupService;
    private final BackupCatalogService backupCatalogService;
    private final RestoreService restoreService;
    private final Validator validator;
    private int exitCode = 0;

    public BackupCliRunner(BackupService backupService, Validator validator, RestoreService restoreService, BackupCatalogService backupCatalogService) {
        this.backupService = backupService;
        this.restoreService = restoreService;
        this.backupCatalogService = backupCatalogService;
        this.validator = validator;
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    @Override
    public void run(ApplicationArguments args) {
        String dbName = getOption(args, "db", null);
        String host = getOption(args, "host", "localhost");
        String user = getOption(args, "user", "root");
        String password = getOption(args, "password", System.getenv("MYSQL_PWD"));
        String output = getOption(args, "output", "./backups");
        String action = getOption(args, "action", "backup");
        Integer port;

        try {
            port = Integer.parseInt(getOption(args, "port", "3306"));
        } catch (NumberFormatException e) {
            System.err.println("Error: Port must be a valid integer");
            this.exitCode = 1;
            return;
        }

        switch (action.toLowerCase()) {
            case "backup" -> handleBackup(args, dbName, host, port, user, password, output);
            case "restore" -> handleRestore(args, dbName, host, port, user, password);
            case "list" -> {
                List<String> backups = backupCatalogService.listBackups(Path.of(output), dbName)
                        .stream().map(s -> s.fileName() + " (" + s.sizeBytes() + " bytes)").toList();
                if (backups.isEmpty()) {
                    System.out.println("No backups found.");
                } else {
                    backups.forEach(System.out::println);
                }
            }
            case "verify" -> handleVerify(args);
            default -> {
                System.err.println("Error: Unknown action '" + action + "'. Use 'backup', 'restore', 'list', or 'verify'.");
                this.exitCode = 1;
            }
        }
    }

    private void handleBackup(
            ApplicationArguments args,
            String dbName,
            String host,
            Integer port,
            String user,
            String password,
            String output) {

        BackupType type;
        try {
            type = BackupType.valueOf(getOption(args, "type", "FULL").toUpperCase());
        } catch (IllegalArgumentException e) {
            System.err.println("Error: Invalid backup type. Use FULL, SCHEMA_ONLY, or DATA_ONLY.");
            this.exitCode = 1;
            return;
        }

        int retentionDays;
        try {
            retentionDays = Integer.parseInt(getOption(args, "retention", "7"));
        } catch (NumberFormatException e) {
            System.err.println("Error: Retention must be a valid integer");
            this.exitCode = 1;
            return;
        }

        BackupRequest request = new BackupRequest(
                dbName,
                host,
                user,
                password,
                type,
                port,
                Path.of(output),
                retentionDays
        );

        Set<ConstraintViolation<BackupRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            violations.forEach(v -> System.err.println("Error: " + v.getMessage()));
            this.exitCode = 1;
            return;
        }

        BackupResult result = backupService.runBackup(request);
        if (result.success()) {
            System.out.printf("Backup succeeded: %s (%d bytes, sha256=%s, took %d ms)%n",
                    result.outputFile(),
                    result.sizeBytes(),
                    result.sha256(),
                    result.duration().toMillis());
        } else {
            System.err.println("Backup failed: " + result.errorMessage());
            this.exitCode = 1;
        }
    }

    private void handleRestore(
            ApplicationArguments args,
            String dbName,
            String host,
            Integer port,
            String user,
            String password) {

        String file = getOption(args, "file", null);
        Path backupFile = (file != null) ? Path.of(file) : null;

        RestoreRequest request = new RestoreRequest(
                dbName,
                host,
                port,
                user,
                password,
                backupFile
        );

        Set<ConstraintViolation<RestoreRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            violations.forEach(v -> System.err.println("Error: " + v.getMessage()));
            this.exitCode = 1;
            return;
        }

        BackupResult result = restoreService.runRestore(request);
        if (result.success()) {
            System.out.printf("Restore succeeded from %s (took %d ms)%n",
                    result.outputFile(),
                    result.duration().toMillis());
        } else {
            System.err.println("Restore failed: " + result.errorMessage());
            this.exitCode = 1;
        }
    }

    private void handleVerify(ApplicationArguments args) {
        String file = getOption(args, "file", null);
        if (file == null || file.isBlank()) {
            System.err.println("Error: --file is required for verify");
            this.exitCode = 1;
            return;
        }

        BackupResult result = backupCatalogService.verifyBackup(Path.of(file));
        if (result.success()) {
            System.out.printf("Verify succeeded: %s (%d bytes, sha256=%s)%n",
                    result.outputFile(),
                    result.sizeBytes(),
                    result.sha256());
        } else {
            System.err.println("Verify failed: " + result.errorMessage());
            this.exitCode = 1;
        }
    }

    private String getOption(ApplicationArguments args, String name, String defaultValue) {
        if (!args.containsOption(name)) {
            return defaultValue;
        }
        List<String> values = args.getOptionValues(name);
        return (values == null || values.isEmpty()) ? defaultValue : values.getFirst();
    }
}
