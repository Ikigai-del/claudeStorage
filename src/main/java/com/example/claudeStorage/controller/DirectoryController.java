package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.response.ResourceResponse;
import com.example.claudeStorage.exception.UnauthorizedException;
import com.example.claudeStorage.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/directory")
public class DirectoryController {
    private final FileStorageService fileStorageService;

    public DirectoryController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }
    @Operation(summary = "Получить список файлов и папок в указанной папке")
    @GetMapping
    public List<ResourceResponse> listDirectory(@RequestParam("path") String path,
                                                HttpSession session) throws Exception {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) {
            throw new UnauthorizedException();
        }

        return fileStorageService.listDirectory(userId, path);

    }
    @Operation(summary = "Создать пустую папку по указанному пути")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResourceResponse resourceResponse (@RequestParam("path") String path, HttpSession session ) throws Exception{
        Long userId = (Long) session.getAttribute("userId");
        if(userId == null){
            throw new UnauthorizedException();
        }
        return fileStorageService.createDirectory(userId, path);
    }
}