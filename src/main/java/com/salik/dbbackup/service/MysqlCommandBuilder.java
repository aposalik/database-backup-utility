package com.salik.dbbackup.service;
import com.salik.dbbackup.domain.BackupRequest;
import com.salik.dbbackup.domain.BackupType;
import com.salik.dbbackup.domain.RestoreRequest;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;

@Component
public class MysqlCommandBuilder {

    public ProcessBuilder buildDumpCommand(BackupRequest request) {
        List<String> command = new ArrayList<>();
        command.add("mysqldump");
        command.add("--host=" + request.host());
        command.add("--port=" + request.port());
        command.add("--user=" + request.username());
        command.add("--single-transaction");
        command.add("--set-gtid-purged=OFF");        


        switch (request.backupType()) {
            case FULL -> {}
            case SCHEMA_ONLY -> command.add("--no-data");
            case DATA_ONLY -> command.add("--no-create-info");
            default -> throw new UnsupportedOperationException(
                    "Backup type not yet supported by mysqldump: " + request.backupType());
        }

        command.add(request.databaseName());

        ProcessBuilder pb = new ProcessBuilder(command);

        if (request.password() != null && !request.password().isBlank()) {
            pb.environment().put("MYSQL_PWD", request.password());
        }

        return pb;
    }


    // creating another mehtod for restorng 
    public ProcessBuilder buildRestoreCommand(RestoreRequest request){
        List<String> command = new ArrayList<>();
        command.add("mysql");
        command.add("--host="+request.host());
        command.add("--port="+request.port());
        command.add("--user="+request.username());
        command.add(request.databaseName());

        ProcessBuilder pb = new ProcessBuilder(command);
        if (request.password() != null && !request.password().isBlank()) {
            pb.environment().put("MYSQL_PWD", request.password());
        }

        return pb;
    }




    

}
