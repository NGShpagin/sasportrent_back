package ru.saschoolsport.catalog.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.saschoolsport.catalog.config.S3Properties;
import ru.saschoolsport.catalog.exception.StorageUnavailableException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ModelImageStorage {

    static final int MAX_BYTES = 5 * 1024 * 1024;

    private final S3Client s3Client;
    private final S3Properties properties;

    public String upload(MultipartFile file) {
        if (isBlank(properties.accessKey()) || isBlank(properties.secretKey())
                || isBlank(properties.bucket()) || isBlank(properties.publicBaseUrl())) {
            throw new StorageUnavailableException("S3 is not configured");
        }
        byte[] bytes = read(file);
        if (bytes.length == 0) {
            throw new IllegalArgumentException("Photo is empty");
        }
        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Photo must be at most 5 MB");
        }
        String extension = extensionOf(bytes);
        String key = "models/" + UUID.randomUUID() + extension;
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .contentType(contentType(extension))
                            .build(),
                    RequestBody.fromBytes(bytes));
        } catch (SdkException ex) {
            throw new StorageUnavailableException("Could not store the photo", ex);
        }
        return publicBase() + "/" + key;
    }

    private String publicBase() {
        String base = properties.publicBaseUrl().trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base;
    }

    private static byte[] read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Photo is empty");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Photo could not be read");
        }
    }

    static String extensionOf(byte[] bytes) {
        if (isJpeg(bytes)) {
            return ".jpg";
        }
        if (isPng(bytes)) {
            return ".png";
        }
        if (isWebp(bytes)) {
            return ".webp";
        }
        throw new IllegalArgumentException("Photo must be a JPEG, PNG, or WebP image");
    }

    private static String contentType(String extension) {
        return switch (extension) {
            case ".png" -> "image/png";
            case ".webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47;
    }

    private static boolean isWebp(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R'
                && bytes[1] == 'I'
                && bytes[2] == 'F'
                && bytes[3] == 'F'
                && bytes[8] == 'W'
                && bytes[9] == 'E'
                && bytes[10] == 'B'
                && bytes[11] == 'P';
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
