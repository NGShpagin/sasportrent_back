package ru.saschoolsport.catalog.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;

import static org.assertj.core.api.Assertions.assertThatCode;

class S3ConfigTest {

    @Test
    void clientStartsWhenStorageKeysAreMissing() {
        S3Properties properties = new S3Properties(
                "https://s3.example",
                "ru-1",
                "bucket",
                "",
                "",
                "https://s3.example/bucket");

        assertThatCode(() -> {
            try (S3Client client = new S3Config().s3Client(properties)) {
                client.serviceName();
            }
        }).doesNotThrowAnyException();
    }
}
