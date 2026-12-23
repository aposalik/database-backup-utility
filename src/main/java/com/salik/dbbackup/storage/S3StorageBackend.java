package com.salik.dbbackup.storage;

import com.salik.dbbackup.config.S3Properties;
import com.salik.dbbackup.domain.BackupSummary;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "s3")
public class S3StorageBackend implements StorageBackend {

    private final S3Properties properties;
    private final S3Client s3Client;

    public S3StorageBackend(S3Properties properties) {
        this.properties = properties;
        this.s3Client = S3Client.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                .forcePathStyle(true)
                .build();
    }

    @Override
    public void store(Path sourceFile, Path destinationDir, String targetFileName) throws IOException {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(targetFileName)
                .build();

        s3Client.putObject(request, sourceFile);
        Files.deleteIfExists(sourceFile);
    }

    @Override
    public InputStream openStream(Path directory, String fileName) {
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(fileName)
                .build();
        return s3Client.getObject(request);
    }

    @Override
    public boolean exists(Path directory, String fileName) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(fileName)
                    .build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    @Override
    public List<BackupSummary> list(Path directory, String databaseName) {
        List<S3Object> objects = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                .bucket(properties.bucket())
                .build())
                .contents();

        Set<String> allKeys = objects.stream()
                .map(S3Object::key)
                .collect(Collectors.toSet());

        return objects.stream()
                .filter(obj -> obj.key().endsWith(".sql.gz"))
                .filter(obj -> databaseName == null || databaseName.isBlank()
                        || obj.key().startsWith(databaseName + "-"))
                .map(obj -> new BackupSummary(
                        obj.key(),
                        obj.size(),
                        obj.lastModified(),
                        allKeys.contains(obj.key() + ".sha256")))
                .sorted(Comparator.comparing(BackupSummary::lastModified).reversed())
                .toList();
    }

    @Override
    public boolean delete(Path directory, String fileName) {
        if (!exists(directory, fileName)) {
            return false;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(properties.bucket())
                .key(fileName)
                .build());
        return true;
    }

    @PreDestroy
    public void close() {
        s3Client.close();
    }
}
