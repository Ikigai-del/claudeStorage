package com.example.claudeStorage.config;

import com.example.claudeStorage.service.FileStorageService;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class MinioBucketInitializer implements ApplicationRunner {
    private final MinioClient minioClient;
    private final String bucket;


    public MinioBucketInitializer(MinioClient minioClient,
                                  @Value("${minio.bucket}") String bucket, FileStorageService fileStorageService) {
        this.minioClient = minioClient;
        this.bucket = bucket;

    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }

    }

}
