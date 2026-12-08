package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.ResourceType;
import com.example.claudeStorage.dto.response.ResourceResponse;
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

            ResourceResponse resource = new ResourceResponse(
                    path, name, file.getSize(), ResourceType.FILE
            );
            resources.add(resource);
        }

        return resources;
    }
}
