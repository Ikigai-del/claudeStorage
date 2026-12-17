package com.example.claudeStorage.controller;

import com.example.claudeStorage.dto.request.SignInRequest;
import com.example.claudeStorage.dto.request.SignUpRequest;
import com.example.claudeStorage.dto.response.UserResponse;
import com.example.claudeStorage.entity.User;
import com.example.claudeStorage.exception.UnauthorizedException;
import com.example.claudeStorage.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    private AuthController(AuthService authService){
        this.authService=authService;
    }
    @Operation(summary = "Зарегистрировать пользователя и начать сессию")
    @PostMapping("/sign-up")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse signUp(@Valid @RequestBody SignUpRequest request,HttpSession session) {
        User user = authService.signUp(request);
        session.setAttribute("userId",user.getId());
        session.setAttribute("username", user.getUsername());
        return new UserResponse(user.getUsername());
    }
    @Operation(summary = "Войти по логину и паролю")
    @PostMapping("/sign-in")
    public UserResponse signIn(@Valid @RequestBody SignInRequest request,HttpSession session){
        User user = authService.authenticate(request);
        session.setAttribute("userId", user.getId());
        session.setAttribute("username", user.getUsername());
        return new UserResponse(user.getUsername());
    }
    @Operation(summary = "Выйти из аккаунта и завершить текущую сессию")
    @PostMapping("/sign-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signOut(HttpSession session) {
        if (session.getAttribute("userId") == null) {
            throw new UnauthorizedException();
        }

        session.invalidate();
    }
}
