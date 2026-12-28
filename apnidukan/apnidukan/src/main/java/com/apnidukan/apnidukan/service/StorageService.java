package com.apnidukan.apnidukan.service;

public interface StorageService {
    void upload(String objectKey, byte[] contents, String contentType, String cacheControl);

    void delete(String objectKey);

    String downloadUrl(String objectKey);
}
