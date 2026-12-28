package com.apnidukan.apnidukan.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
@EnableConfigurationProperties(R2Properties.class)
public class R2StorageConfiguration {
    @Bean
    @ConditionalOnProperty(prefix = "storage.r2", name = "enabled", havingValue = "true")
    public S3Client r2S3Client(R2Properties properties) {
        validate(properties);
        return S3Client.builder()
                .endpointOverride(endpoint(properties))
                .region(Region.of("auto"))
                .credentialsProvider(credentials(properties))
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "storage.r2", name = "enabled", havingValue = "true")
    public S3Presigner r2S3Presigner(R2Properties properties) {
        validate(properties);
        return S3Presigner.builder()
                .endpointOverride(endpoint(properties))
                .region(Region.of("auto"))
                .credentialsProvider(credentials(properties))
                .build();
    }

    private void validate(R2Properties properties) {
        if (isBlank(properties.getAccountId()) || isBlank(properties.getAccessKeyId())
                || isBlank(properties.getSecretAccessKey()) || isBlank(properties.getBucket())) {
            throw new IllegalStateException(
                    "R2 enabled but one or more required storage settings are missing");
        }
        if (!isBlank(properties.getPublicBaseUrl())) {
            URI publicBaseUrl;
            try {
                publicBaseUrl = URI.create(properties.getPublicBaseUrl().trim());
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("R2 public base URL must be a valid HTTPS URL", exception);
            }
            if (!"https".equalsIgnoreCase(publicBaseUrl.getScheme()) || publicBaseUrl.getHost() == null
                    || publicBaseUrl.getUserInfo() != null || publicBaseUrl.getQuery() != null
                    || publicBaseUrl.getFragment() != null) {
                throw new IllegalStateException("R2 public base URL must be a valid HTTPS URL");
            }
        }
    }

    private URI endpoint(R2Properties properties) {
        return URI.create("https://" + properties.getAccountId().trim() + ".r2.cloudflarestorage.com");
    }

    private StaticCredentialsProvider credentials(R2Properties properties) {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(
                properties.getAccessKeyId(), properties.getSecretAccessKey()));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
