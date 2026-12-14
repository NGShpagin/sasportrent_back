package ru.saschoolsport.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import ru.saschoolsport.catalog.config.S3Properties;
import ru.saschoolsport.catalog.exception.StorageUnavailableException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModelPhotoStorageTest {

    @Mock S3Client s3Client;
    ModelImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new ModelImageStorage(s3Client, new S3Properties(
                "https://s3.example",
                "ru-1",
                "bucket",
                "access",
                "secret",
                "https://s3.example/bucket/"));
    }

    @Test
    void upload_storesAJpegAndReturnsItsPublicUrl() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        byte[] jpeg = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};

        String link = storage.upload(new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpeg));

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("bucket");
        assertThat(request.getValue().key()).startsWith("models/").endsWith(".jpg");
        assertThat(request.getValue().contentType()).isEqualTo("image/jpeg");
        assertThat(link).startsWith("https://s3.example/bucket/models/").endsWith(".jpg");
    }

    @Test
    void upload_rejectsAFileThatIsNotAnImage() {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        assertThatThrownBy(() -> storage.upload(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Photo must be a JPEG, PNG, or WebP image");
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void upload_reportsMissingCredentials() {
        ModelImageStorage unconfigured = new ModelImageStorage(s3Client, new S3Properties(
                "https://s3.example", "ru-1", "bucket", "", "", "https://s3.example/bucket"));

        assertThatThrownBy(() -> unconfigured.upload(
                new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})))
                .isInstanceOf(StorageUnavailableException.class)
                .hasMessage("S3 is not configured");
    }
}
