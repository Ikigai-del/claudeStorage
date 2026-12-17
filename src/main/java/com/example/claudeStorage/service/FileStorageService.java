package com.example.claudeStorage.service;

import com.example.claudeStorage.dto.ResourceType;
import com.example.claudeStorage.dto.response.ErrorResponse;
import com.example.claudeStorage.dto.response.ResourceResponse;
import com.example.claudeStorage.exception.InvalidResourcePathException;
import com.example.claudeStorage.exception.ResourceAlreadyExistsException;
import com.example.claudeStorage.exception.ResourceNotFoundException;
import io.minio.*;
import io.minio.errors.ErrorResponseException;

import java.io.OutputStream;
import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestParam;

import javax.management.ObjectName;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;


@Service
public class FileStorageService {
    private final MinioClient minioClient;
    private final String bucket;

    public FileStorageService(MinioClient minioClient, @Value("${minio.bucket}") String bucket) {
        this.minioClient = minioClient;
        this.bucket = bucket;
    }

    public long getFileSize(String objectName) throws Exception {
        var args = StatObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build();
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

    public List<ResourceResponse> listDirectory(Long userId, String path) throws Exception {
        validateDirectoryPath(path, true);
        String prefix = "user-" + userId + "-files/" + path;
        if (!path.isEmpty() && !directoryExist(prefix)) {
            throw new ResourceNotFoundException("Direction not found");
        }
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .recursive(false)
                .prefix(prefix)
                .build();

        List<ResourceResponse> resource = new ArrayList<>();
        for (var results : minioClient.listObjects(args)) {
            var item = results.get();
            String key = item.objectName();
            if (key.equals(prefix)) {
                continue;
            }
            String name = key.substring(prefix.length());

            if (item.isDir()) {
                String directoryName = name.substring(0, name.length() - 1);
                resource.add(new ResourceResponse(path, directoryName, null, ResourceType.DIRECTORY));
            } else {
                resource.add(new ResourceResponse(path, name, item.size(), ResourceType.FILE));
            }
        }
        return resource;
    }

    public ResourceResponse createDirectory(Long userId, String path) throws Exception {
        validateDirectoryPath(path, false);
        if (path == null || path.isBlank() || path.startsWith("/")
                || !path.endsWith("/") || path.contains("\\")) {
            throw new InvalidResourcePathException("Invalid directory path");
        }

        String directoryPath = path.substring(0, path.length() - 1);
        for (String segment : directoryPath.split("/", -1)) {
            if (segment.isBlank() || segment.equals(".") || segment.equals("..")) {
                throw new InvalidResourcePathException("Invalid directory path");
            }
        }

        int lastSlash = directoryPath.lastIndexOf('/');
        String parentPath = directoryPath.substring(0, lastSlash + 1);
        String name = directoryPath.substring(lastSlash + 1);
        String userRoot = "user-" + userId + "-files/";

        if (!parentPath.isEmpty() && !directoryExist(userRoot + parentPath)) {
            throw new ResourceNotFoundException("Parent directory not found");
        }

        String directoryKey = userRoot + path;
        if (directoryExist(directoryKey)) {
            throw new ResourceAlreadyExistsException("Directory already exists");
        }

        try (InputStream content = InputStream.nullInputStream()) {
            upload(directoryKey, content, 0L);
        }

        return new ResourceResponse(parentPath, name, null, ResourceType.DIRECTORY);
    }

    public void deleteObject(String objectName) throws Exception {
        var args = RemoveObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build();
        minioClient.removeObject(args);
    }

    public void deleteResource(Long userId, String path) throws Exception {
        validateResourcePath(path);
        String objectName = "user-" + userId + "-files/" + path;
        if (!path.endsWith("/")) {
            getFileSize(objectName);
            deleteObject(objectName);
            return;
        }
        if (!directoryExist(objectName)) {
            throw new ResourceNotFoundException("Directory not found");
        }
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(objectName)
                .recursive(true)
                .build();
        for (var result : minioClient.listObjects(args)) {
            var item = result.get();
            deleteObject(item.objectName());
        }
    }

    public InputStream downloadFile(Long userId, String path) throws Exception {
        String objectName = "user-" + userId + "-files/" + path;
        var args = GetObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build();
        try {
            return minioClient.getObject(args);
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) {
                throw new ResourceNotFoundException("File not Found");
            }
            throw e;
        }

    }

    public void downloadDirectory(Long userId, String path,
                                  OutputStream outputStream) throws Exception {
        String prefix = "user-" + userId + "-files/" + path;
        if (!directoryExist(prefix)) {
            throw new ResourceNotFoundException("Directory not found");
        }
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(prefix)
                .recursive(true)
                .build();
        var objects = minioClient.listObjects(args);
        try (ZipOutputStream zip = new ZipOutputStream(outputStream)) {
            for (var result : objects) {
                var item = result.get();
                String key = item.objectName();
                if (key.equals(prefix)) {
                    continue;
                }
                String entryName = key.substring(prefix.length());
                if (entryName.startsWith("/") || entryName.contains("\\")) {
                    throw new InvalidResourcePathException("Invalid enty path");
                }
                for (String segment : entryName.split("/")) {
                    if (segment.equals(".") || segment.equals("..") || segment.isBlank()) {
                        throw new InvalidResourcePathException("Invalid entry path");
                    }
                }
                ZipEntry entry = new ZipEntry(entryName);
                zip.putNextEntry(entry);
                if (!entryName.endsWith("/")) {
                    var fileArgs = GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(key)
                            .build();
                    try (InputStream content = minioClient.getObject(fileArgs)) {
                        content.transferTo(zip);
                    }
                }
                zip.closeEntry();
            }
        }
    }

    private void copyObject(String from, String to) throws Exception {
        var source = CopySource.builder()
                .bucket(bucket)
                .object(from)
                .build();

        var args = CopyObjectArgs.builder()
                .bucket(bucket)
                .object(to)
                .source(source)
                .build();

        minioClient.copyObject(args);
    }

    public ResourceResponse moveResource(Long userId, String from,
                                         String to) throws Exception {
        validateResourcePath(from);
        validateResourcePath(to);

        if (from.equals(to)) {
            throw new InvalidResourcePathException("Paths are identical");
        }

        if (from.endsWith("/") != to.endsWith("/")) {
            throw new InvalidResourcePathException("Resource types must match");
        }

        String userRoot = "user-" + userId + "-files/";
        String sourceKey = userRoot + from;
        String destinationKey = userRoot + to;

        if (!from.endsWith("/")) {
            long size = getFileSize(sourceKey);

            if (fileExist(destinationKey)) {
                throw new ResourceAlreadyExistsException("File already exists");
            }

            int lastSlash = to.lastIndexOf('/');
            String parentPath = to.substring(0, lastSlash + 1);

            if (!parentPath.isEmpty() && !directoryExist(userRoot + parentPath)) {
                throw new ResourceNotFoundException("Parent directory not found");
            }

            copyObject(sourceKey, destinationKey);
            deleteObject(sourceKey);

            String name = to.substring(lastSlash + 1);
            return new ResourceResponse(parentPath, name, size, ResourceType.FILE);
        }
        if (to.startsWith(from)) {
            throw new InvalidResourcePathException("Cannot move a directory into itself");
        }

        if (!directoryExist(sourceKey)) {
            throw new ResourceNotFoundException("Source directory not found");
        }

        if (directoryExist(destinationKey)) {
            throw new ResourceAlreadyExistsException("Destination directory already exists");
        }

        String directoryPath = to.substring(0, to.length() - 1);
        int lastSlash = directoryPath.lastIndexOf('/');
        String parentPath = directoryPath.substring(0, lastSlash + 1);
        String name = directoryPath.substring(lastSlash + 1);

        if (!parentPath.isEmpty() && !directoryExist(userRoot + parentPath)) {
            throw new ResourceNotFoundException("Parent directory not found");
        }
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(sourceKey)
                .recursive(true)
                .build();
        List<String> copiedSourceKeys = new ArrayList<>();
        for (var result : minioClient.listObjects(args)) {
            var item = result.get();
            String oldkey = item.objectName();
            String relativePath = oldkey.substring(sourceKey.length());
            String newKey = destinationKey + relativePath;
            copyObject(oldkey, newKey);
            copiedSourceKeys.add(oldkey);
        }
        for (String oldKey : copiedSourceKeys) {
            deleteObject(oldKey);
        }
        return new ResourceResponse(parentPath, name, null, ResourceType.DIRECTORY);

    }

    private boolean fileExist(String objectName) throws Exception {
        try {
            getFileSize(objectName);
            return true;
        } catch (ResourceNotFoundException e) {
            return false;
        }
    }

    public List<ResourceResponse> searchResources(Long userId, String query) throws Exception {
        if (query == null || query.isBlank()) {
            throw new InvalidResourcePathException("Search query must not be blank");
        }
        String prefix = "user-" + userId + "-files/"    ;
        var args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(prefix)
                .recursive(true)
                .build();
        List<ResourceResponse> resource = new ArrayList<>();
        Set<String> seenDirectories = new HashSet<>();
        for (var result : minioClient.listObjects(args)) {
            var item = result.get();
            String relitivePath = item.objectName().substring(prefix.length());
            if (relitivePath.isBlank() || relitivePath.startsWith("/")) {
                continue;
            }
                int slash = relitivePath.lastIndexOf('/');
                while (slash >=0){
                    seenDirectories.add(relitivePath.substring(0,slash + 1));
                    slash = relitivePath.lastIndexOf('/',slash -1);
                }
                if(relitivePath.endsWith("/")){
                    continue;
                }
            int lastSlash = relitivePath.lastIndexOf('/');
            String parentPath = relitivePath.substring(0, lastSlash + 1);
            String name = relitivePath.substring(lastSlash + 1);
            if (name.contains(query)) {
                resource.add(new ResourceResponse(parentPath, name, item.size(), ResourceType.FILE));
            }
        }
        for(String directoryPath : seenDirectories){
            String pathWithoutSlash = directoryPath.substring(0,directoryPath.length() -1);
            int lastSlash = pathWithoutSlash.lastIndexOf('/');
            String parentPath = pathWithoutSlash.substring(0,lastSlash + 1 );
            String name = pathWithoutSlash.substring(lastSlash +1);
           if(name.contains(query)){
               resource.add(new ResourceResponse(parentPath, name,null, ResourceType.DIRECTORY));
           }
        }
        return resource;
    }
    public void validateResourcePath(String path) {
        if (path == null || path.isBlank()
                || path.startsWith("/") || path.contains("\\")) {
            throw new InvalidResourcePathException("Invalid path");
        }

        String cleanPath = path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;

        for (String segment : cleanPath.split("/", -1)) {
            if (segment.isBlank() || segment.equals(".") || segment.equals("..")) {
                throw new InvalidResourcePathException("Invalid path");
            }
        }
    }
    public void validateDirectoryPath(String path, boolean allowRoot) {
        if (allowRoot && "".equals(path)) {
            return;
        }

        if (path == null || path.isBlank() || path.startsWith("/")
                || !path.endsWith("/") || path.contains("\\")) {
            throw new InvalidResourcePathException("Invalid directory path");
        }

        String directoryPath = path.substring(0, path.length() - 1);

        for (String segment : directoryPath.split("/", -1)) {
            if (segment.isBlank() || segment.equals(".") || segment.equals("..")) {
                throw new InvalidResourcePathException("Invalid directory path");
            }
        }
    }
}