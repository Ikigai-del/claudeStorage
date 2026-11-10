package com.example.claudeStorage.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotBlank @Size(min = 5, max = 20) String username,
        @NotBlank @Size(min = 5, max = 20) String password
) {
}
