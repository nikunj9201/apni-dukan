package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.config.R2Properties;
import com.apnidukan.apnidukan.exception.ApiException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import org.springframework.http.HttpStatus;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class R2StorageService implements StorageService {
    private static final Duration DOWNLOAD_URL_TTL = Duration.ofMinutes(10);
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final R2Properties properties;
    private final ObjectProvider<S3Client> s3ClientProvider;
    private final ObjectProvider<S3Presigner> presignerProvider;

    public R2StorageService(R2Properties properties,
                            ObjectProvider<S3Client> s3ClientProvider,
                            ObjectProvider<S3Presigner> presignerProvider) {
        this.properties = properties;
        this.s3ClientProvider = s3ClientProvider;
        this.presignerProvider = presignerProvider;
    }

    @Override
    public void upload(String objectKey, byte[] contents, String contentType, String cacheControl) {
        S3Client client = requireClient();
        String effectiveCacheControl = properties.getPublicBaseUrl() != null
                && !properties.getPublicBaseUrl().isBlank()
                ? (cacheControl == null ? CACHE_CONTROL : cacheControl)
                : "private, max-age=300";
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.getBucket())
                .key(objectKey)
                .contentType(contentType)
                .cacheControl(effectiveCacheControl)
                .contentLength((long) contents.length)
                .build();
        client.putObject(request, RequestBody.fromBytes(contents));
    }

    @Override
    public void delete(String objectKey) {
        requireClient().deleteObject(DeleteObjectRequest.builder()
                .bucket(properties.getBucket())
                .key(objectKey)
                .build());
    }

    @Override
    public String downloadUrl(String objectKey) {
        if (properties.getPublicBaseUrl() != null && !properties.getPublicBaseUrl().isBlank()) {
            String encodedKey = encodeKey(objectKey);
            return properties.getPublicBaseUrl().replaceAll("/+$", "") + "/" + encodedKey;
        }
        S3Presigner presigner = presignerProvider.getIfAvailable();
        if (presigner == null) {
            throw storageDisabled();
        }
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(properties.getBucket())
                .key(objectKey)
                .build();
        return presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(DOWNLOAD_URL_TTL)
                .getObjectRequest(getObjectRequest)
                .build()).url().toString();
    }

    private S3Client requireClient() {
        S3Client client = s3ClientProvider.getIfAvailable();
        if (client == null) {
            throw storageDisabled();
        }
        return client;
    }

    private ApiException storageDisabled() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE",
                "Image storage is not configured");
    }

    private String encodeKey(String key) {
        String[] segments = key.split("/");
        return java.util.Arrays.stream(segments)
                .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(java.util.stream.Collectors.joining("/"));
    }
}
