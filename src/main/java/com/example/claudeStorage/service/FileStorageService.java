package com.example.claudeStorage.service;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;

@Service
public class FileStorageService {
    private final MinioClient minioClient;
    private final String bucket;

    public FileStorageService(MinioClient minioClient, @Value("${minio.bucket}") String bucket) {
        this.minioClient = minioClient;
        this.bucket = bucket;
    }

    public long getFileSize(String objectName) throws Exception {
        var args = StatObjectArgs.builder().bucket(bucket).object(objectName).build();
        var stat = minioClient.statObject(args);
        return stat.size();
    }
    public void upload(String objectName, InputStream content, long size) throws Exception {
        var args = PutObjectArgs.builder().bucket(bucket).object(objectName).stream(content,size,-1).build();
        minioClient.putObject(args);

    }
}
