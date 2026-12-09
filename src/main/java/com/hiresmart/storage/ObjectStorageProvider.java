package com.hiresmart.storage;

/**
 * Provider-agnostic interface for private/public cloud object storage (e.g., Cloudflare R2, S3, Supabase Storage).
 */
public interface ObjectStorageProvider {

    boolean isAvailable();

    String getProviderName();

    void putObject(String key, byte[] content, String contentType);

    byte[] getObject(String key);

    void deleteObject(String key);
}
