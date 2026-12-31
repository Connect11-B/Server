package com.connect11.server.domain.file.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FileType {
    ITEM_IMAGE(".png", "image/png"),
    RENTAL_SIGNATURE(".enc", "image/png"),
    RENTAL_APPLICATION(".enc", "application/pdf");

    private final String extension;
    private final String contentType;
}
