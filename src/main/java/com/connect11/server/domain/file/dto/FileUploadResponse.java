package com.connect11.server.domain.file.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FileUploadResponse(Long fileId, String url) {
}
