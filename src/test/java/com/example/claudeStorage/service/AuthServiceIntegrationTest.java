package com.example.claudeStorage.service;

import com.example.claudeStorage.config.MinioBucketInitializer;
import com.example.claudeStorage.dto.request.SignUpRequest;
import com.example.claudeStorage.exception.UsernameAlreadyExistsException;
import com.example.claudeStorage.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
class AuthServiceIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17");

    @MockitoBean
    MinioBucketInitializer minioBucketInitializer;

    @Autowired
    AuthService authService;

    @Autowired
    UserRepository userRepository;

    @Test
    void signUpSavesUserToDatabase() {
        var request = new SignUpRequest("testuser01", "password123");

        assertFalse(userRepository.existsByUsername(request.username()));

        authService.signUp(request);

        assertTrue(userRepository.existsByUsername(request.username()));
    }

    @Test
    void signUpThrowsExceptionWhenUsernameAlreadyExists() {
        var request = new SignUpRequest("duplicate01", "password123");
        authService.signUp(request);

        assertThrows(
                UsernameAlreadyExistsException.class,
                () -> authService.signUp(request)
        );
    }
}