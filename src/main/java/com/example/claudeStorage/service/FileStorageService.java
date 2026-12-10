package com.example.claudeStorage.service;

import com.example.claudeStorage.dto.ResourceType;
import com.example.claudeStorage.dto.response.ResourceResponse;
import com.example.claudeStorage.exception.ResourceAlreadyExistsException;
import com.example.claudeStorage.exception.ResourceNotFoundException;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import org.hibernate.mapping.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Map;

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
        try {
            return minioClient.statObject(args).size();
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) {
                throw new ResourceNotFoundException("File not found");
            }
            throw e;
        }

    }

    public void upload(String objectName, InputStream content, long size) throws Exception {
        var args = PutObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .stream(content, size, -1)
                .extraHeaders(Map.of("If-None-Match", "*"))
                .build();

        try {
            minioClient.putObject(args);
        } catch (ErrorResponseException e) {
            if (e.response().code() == 412) {
                throw new ResourceAlreadyExistsException("File already exists");
            }

            throw e;
        }
    }


    public boolean directoryExist(String prefix) throws Exception {
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(prefix)
                .recursive(true)
                .maxKeys(1)
                .build();

        var iterator = minioClient.listObjects(args).iterator();
        if (!iterator.hasNext()) {
            return false;
        }
        iterator.next().get();
        return true;
    }
    public List <ResourceResponse> listDirectory (Long userId, String path) throws Exception{
    String prefix = "user-" + userId + "-files/" + path;
    var args = ListObjectsArgs.builder()
            .bucket(bucket)
            .recursive(false)
            .prefix(prefix)
            .build();

    List <ResourceResponse> resource = new ArrayList<>();
        for( var results : minioClient.listObjects(args)){
            var item = results.get();
            String key = item.objectName();
            if(key.equals(prefix)){
                continue;
            }
            String name = key.substring(prefix.length());

            if(item.isDir()){
                String directoryName = name.substring(0, name.length() - 1);
                resource.add(new ResourceResponse(path,directoryName,null, ResourceType.DIRECTORY));
            }else {
                resource.add(new ResourceResponse(path,name, item.size(),ResourceType.FILE));
            }
        }
return resource;
    }


}


