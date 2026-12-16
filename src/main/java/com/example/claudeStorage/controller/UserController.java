package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.response.UserResponse;
import com.example.claudeStorage.exception.UnauthorizedException;
import com.example.claudeStorage.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.http.HttpRequest;

@RestController
@RequestMapping("/api/user")
public class UserController {
    @Operation(summary = "Получить логин текущего пользователя")
    @GetMapping("/me")
    public UserResponse me(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("username") == null) {
            throw new UnauthorizedException();
        }
        return new UserResponse((String) session.getAttribute("username"));
    }
}