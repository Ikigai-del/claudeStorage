package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.ResourceType;
import com.example.claudeStorage.dto.response.ResourceResponse;
import com.example.claudeStorage.exception.InvalidResourcePathException;
import com.example.claudeStorage.exception.ResourceNotFoundException;
import com.example.claudeStorage.exception.UnauthorizedException;
import com.example.claudeStorage.service.FileStorageService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.Operation;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/resource")
public class ResourceController {
    private final FileStorageService fileStorageService;

    private ResourceController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }
    @Operation(summary = "Загрузить один или несколько файлов в указанную папку")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<ResourceResponse> upload(
            @RequestParam("path") String path,
            @RequestParam("object") List<MultipartFile> files,
            HttpSession session
    ) throws Exception {

        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthorizedException();
        }


        fileStorageService.validateDirectoryPath(path, true);

        for (MultipartFile file : files) {
            String name = file.getOriginalFilename();

            fileStorageService.validateResourcePath(name);

            if (name.endsWith("/")) {
                throw new InvalidResourcePathException("Invalid file name");
            }
        }

        List<ResourceResponse> resources = new ArrayList<>();

        for (MultipartFile file : files) {
            String name = file.getOriginalFilename();
            String objectName = "user-" + userId + "-files/" + path + name;

            try (var content = file.getInputStream()) {
                fileStorageService.upload(objectName, content, file.getSize());
            }

            String fullPath = path + name;
            int lastSlah = fullPath.lastIndexOf('/');
            String parentPath = fullPath.substring(0, lastSlah + 1);
            String fileName = fullPath.substring(lastSlah + 1);

            ResourceResponse resource = new ResourceResponse(
                    parentPath, fileName, file.getSize(), ResourceType.FILE
            );
            resources.add(resource);
        }

        return resources;
    }
    @Operation(summary = "Получить информацию о файле или папке по пути")
    @GetMapping
    public ResourceResponse getInfo(@RequestParam("path") String path, HttpSession session) throws Exception {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthorizedException();
        }
        fileStorageService.validateResourcePath(path);
        String objectName = "user-" + userId + "-files/" + path;
        if (path.endsWith("/")) {
            if (!fileStorageService.directoryExist(objectName)) {
                throw new ResourceNotFoundException("Directory not found");

            }
            String directoryPath = path.substring(0, path.length() - 1);
            int lastSlash = directoryPath.lastIndexOf('/');
            String parentPath = directoryPath.substring(0, lastSlash + 1);
            String directoryName = directoryPath.substring(lastSlash + 1);
            return new ResourceResponse(parentPath, directoryName, null, ResourceType.DIRECTORY);
        }
        long size = fileStorageService.getFileSize(objectName);

        int lastSlash = path.lastIndexOf('/');
        String parentPath = path.substring(0, lastSlash + 1);
        String fileName = path.substring(lastSlash + 1);

        return new ResourceResponse(parentPath, fileName, size, ResourceType.FILE);
    }
    @Operation(summary = "Удалить файл или папку со всем содержимым")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResource(
            @RequestParam("path") String path,
            HttpSession session
    ) throws Exception {
        Long userId = (Long) session.getAttribute("userId");

        if (userId == null) {
            throw new UnauthorizedException();
        }

        fileStorageService.deleteResource(userId, path);
    }
    @Operation(summary = "Скачать файл или содержимое папки в виде ZIP-архива")
    @GetMapping("/download")
    public void download(@RequestParam("path") String path,
                         HttpSession session, HttpServletResponse response) throws Exception {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthorizedException();
        }
        fileStorageService.validateResourcePath(path);
        if(path.endsWith("/")){
            String directPath = path.substring(0,path.length() -1);
            String directName = directPath.substring(directPath.lastIndexOf("/") + 1 );
                response.setContentType("application/zip");
                response.setHeader("Content-Disposition", ContentDisposition.attachment()
                        .filename(directName +".zip",StandardCharsets.UTF_8)
                        .build()
                        .toString());
                fileStorageService.downloadDirectory(userId, path, response.getOutputStream());
            return;
        }

        String fileName = path.substring(path.lastIndexOf('/') + 1);
        try (InputStream content = fileStorageService.downloadFile(userId,path)){
            response.setContentType("application/octet-stream");
                response.setHeader("Content-Disposition",
            ContentDisposition.attachment()
                    .filename(fileName, StandardCharsets.UTF_8)
                    .build()
                    .toString());
            content.transferTo(response.getOutputStream());

        }
    }
    @Operation(summary = "Переместить или переименовать файл или папку")
    @PostMapping("/move")
    public ResourceResponse moveResource(@RequestParam("from") String from,
                                         @RequestParam("to") String to,
                                         HttpSession session) throws Exception{
        Long userId = (Long) session.getAttribute("userId");
        if(userId == null){
            throw new UnauthorizedException();
        }
       return fileStorageService.moveResource(userId,from,to);
    }
    @Operation(summary = "Поиск файлов и папок текущего пользователя по части имени")
    @GetMapping("/search")
    public List <ResourceResponse>  searchResources (@RequestParam("query")String query,
                                             HttpSession session) throws Exception{
        Long userId = (Long) session.getAttribute("userId");
        if(userId == null){
            throw new UnauthorizedException();
        }
        return fileStorageService.searchResources(userId,query);
    }
}

