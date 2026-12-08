package com.example.claudeStorage.dto.response;

import com.example.claudeStorage.dto.ResourceType;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResourceResponse(String path, String name, Long size, ResourceType type) {}