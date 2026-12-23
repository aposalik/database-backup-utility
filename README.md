# Database Backup Utility

A Spring Boot CLI tool for backing up and restoring MySQL databases, with support for local and S3 storage backends.
https://roadmap.sh/projects/database-backup-utility

## Requirements

- Java 21+
- Maven 3.9+
- `mysqldump` and `mysql` on your `PATH`

## Build

```bash
mvn clean package -q
```

## Usage

Run the JAR with `--action=<action>` and the relevant options.

### Backup

```bash
java -jar target/database-backup-utility-0.0.1-SNAPSHOT.jar \
  --action=backup \
  --db=mydb \
  --host=localhost \
  --port=3306 \
  --user=root \
  --password=secret \
  --output=./backups \
  --retention=7
```

### Restore

```bash
java -jar target/database-backup-utility-0.0.1-SNAPSHOT.jar \
  --action=restore \
  --db=mydb \
  --host=localhost \
  --port=3306 \
  --user=root \
  --password=secret \
  --file=./backups/mydb-20261209-120000.sql.gz
```

### List Backups

```bash
java -jar target/database-backup-utility-0.0.1-SNAPSHOT.jar \
  --action=list \
  --db=mydb \
  --output=./backups
```

## Configuration

Edit `src/main/resources/application.properties`:

| Property | Default | Description |
|---|---|---|
| `storage.type` | `local` | Storage backend: `local` or `s3` |
| `storage.s3.endpoint` | `http://localhost:9000` | S3 / MinIO endpoint |
| `storage.s3.bucket` | `db-backups` | S3 bucket name |
| `storage.s3.region` | `us-east-1` | AWS region |
| `storage.s3.access-key` | `minioadmin` | S3 access key |
| `storage.s3.secret-key` | `minioadmin` | S3 secret key |

### Use S3 storage

Set `storage.type=s3` in `application.properties` and configure the S3 properties above, or pass them as environment variables:

```bash
STORAGE_S3_ACCESS_KEY=<key> STORAGE_S3_SECRET_KEY=<secret> java -jar ...
```

## Running Tests

```bash
mvn test
```

## Project Structure

```
src/main/java/com/salik/dbbackup/
├── cli/                  # BackupCliRunner — CLI entry point
├── config/               # S3Properties — configuration binding
├── domain/               # BackupRequest, BackupResult, BackupSummary, BackupType, RestoreRequest
├── service/              # BackupService, RestoreService, BackupCatalogService, RetentionService, MysqlCommandBuilder
└── storage/              # StorageBackend interface, LocalStorageBackend, S3StorageBackend
```
