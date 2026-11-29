package com.hiresmart.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

@Configuration
public class CloudflareR2Config {

    @Value("${cloudflare.r2.endpoint:${app.r2.endpoint:https://95bcc8edfbed54ba3ad8e223b3ca67ac.r2.cloudflarestorage.com}}")
    private String endpoint;

    @Value("${cloudflare.r2.access-key:${app.r2.access-key:${R2_ACCESS_KEY:}}}")
    private String accessKey;

    @Value("${cloudflare.r2.secret-key:${app.r2.secret-key:${R2_SECRET_KEY:}}}")
    private String secretKey;

    @Bean
    public S3Client s3Client() {
        // Only create the S3Client bean when valid, non-placeholder R2 credentials & endpoint are configured
        if (accessKey == null || accessKey.isBlank() || accessKey.contains("<") ||
            secretKey == null || secretKey.isBlank() || secretKey.contains("<") ||
            endpoint == null || endpoint.isBlank() || endpoint.contains("<") || endpoint.contains("example-account-id")) {
            System.out.println("ℹ️ [Cloudflare R2] Not configured or placeholder values detected. Using local storage fallback.");
            return null;
        }

        try {
            return S3Client.builder()
                    .endpointOverride(URI.create(endpoint))
                    .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(accessKey, secretKey)
                    ))
                    .region(Region.of("auto"))
                    .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true)
                            .build())
                    .build();
        } catch (Exception e) {
            System.err.println("⚠️ [Cloudflare R2] Could not initialize S3Client with endpoint '" + endpoint + "': " + e.getMessage());
            return null;
        }
    }
}
