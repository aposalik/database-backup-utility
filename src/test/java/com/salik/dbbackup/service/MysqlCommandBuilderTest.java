package com.salik.dbbackup.service;

import com.salik.dbbackup.domain.BackupRequest;
import com.salik.dbbackup.domain.BackupType;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class MysqlCommandBuilderTest {
    private final MysqlCommandBuilder builder = new MysqlCommandBuilder();

    @Test
    void buildDumpCommand_includesFlagsAndSetsEnvPassword() {
        var request = new BackupRequest("mydb", "localhost", "user", "secret", BackupType.FULL, 3306, Path.of("./backups"), 7);
        ProcessBuilder pb = builder.buildDumpCommand(request);
        assertThat(pb.command()).contains("--single-transaction", "mydb");
        assertThat(pb.command()).doesNotContain("secret");
        assertThat(pb.environment().get("MYSQL_PWD")).isEqualTo("secret");
    }

    @Test
    void buildRestoreCommand_usesMysqlBinary() {
        // Assert pb.command().getFirst() is "mysql" and MYSQL_PWD is set
        var request = new com.salik.dbbackup.domain.RestoreRequest("mydb", "localhost", 3306, "user", "secret", Path.of("./backups"));
        ProcessBuilder pb = builder.buildRestoreCommand(request);
        assertThat(pb.command().get(0)).isEqualTo("mysql");
        assertThat(pb.environment().get("MYSQL_PWD")).isEqualTo("secret");
    }
}
