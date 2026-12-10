package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.ResourceType;
import com.example.claudeStorage.dto.response.ResourceResponse;
import com.example.claudeStorage.exception.ResourceNotFoundException;
import com.example.claudeStorage.exception.UnauthorizedException;
import com.example.claudeStorage.service.FileStorageService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/resource")
public class ResourceController {
    private final FileStorageService fileStorageService;
    private ResourceController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<ResourceResponse> upload(
            @RequestParam("path") String path,
            @RequestParam("file") List<MultipartFile> files,
            HttpSession session
    ) throws Exception {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthorizedException();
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
            String parentPath = fullPath.substring( 0,lastSlah + 1);
            String fileName  = fullPath.substring(lastSlah + 1 );
            ResourceResponse resource = new ResourceResponse(
                    parentPath, fileName, file.getSize(), ResourceType.FILE
            );
            resources.add(resource);
        }

        return resources;
    }
    @GetMapping
    public ResourceResponse getInfo (@RequestParam ("path") String path, HttpSession session) throws Exception {
        Long userId = (Long) session.getAttribute("userId");
        if(userId == null){
            throw new UnauthorizedException();
        }
        String objectName = "user-" + userId + "-files/" + path;
        if(path.endsWith("/")){
            if(!fileStorageService.directoryExist(objectName)){
                throw new ResourceNotFoundException("Directory not found");

            }
            String directoryPath = path.substring(0, path.length()- 1);
            int lastSlash = directoryPath.lastIndexOf('/');
            String parentPath = directoryPath.substring(0, lastSlash + 1 );
            String directoryName = directoryPath.substring(lastSlash + 1);
            return new ResourceResponse(parentPath, directoryName,null,ResourceType.DIRECTORY);
        }
       long size = fileStorageService.getFileSize(objectName);

       int lastSlash =  path.lastIndexOf('/');
       String parentPath = path.substring(0, lastSlash +1);
       String fileName = path.substring(lastSlash + 1);

       return new ResourceResponse(parentPath,fileName, size, ResourceType.FILE);
    }

}
