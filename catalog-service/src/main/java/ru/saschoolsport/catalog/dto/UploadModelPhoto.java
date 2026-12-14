package ru.saschoolsport.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public final class UploadModelPhoto {

    private UploadModelPhoto() {
    }

    @Schema(name = "ImageLinkResponse")
    public record Response(
            String imageLink) {
    }
}
