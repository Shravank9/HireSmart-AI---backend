package com.hiresmart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class HireSmartApplication {
    public static void main(String[] args) {
        String dbUrl = System.getenv("DB_URL");
        System.out.println("==================================================");
        System.out.println("🔍 DB_URL env: " + dbUrl);
        System.out.println("🔍 SPRING_PROFILES_ACTIVE env: " + System.getenv("SPRING_PROFILES_ACTIVE"));
        
        if (dbUrl == null || dbUrl.contains("localhost") || dbUrl.isBlank()) {
            System.out.println("⚡ Overriding localhost with live TiDB Cloud database configuration...");
            System.setProperty("spring.datasource.url", "jdbc:mysql://gateway01.ap-southeast-1.prod.aws.tidbcloud.com:4000/hiresmart_db?sslMode=REQUIRED&serverTimezone=UTC");
            System.setProperty("spring.datasource.username", "2VrLcG328TvNkAx.root");
            System.setProperty("spring.datasource.password", "YJrdOwKVwUkJRGI8");
            System.setProperty("spring.datasource.driver-class-name", "com.mysql.cj.jdbc.Driver");
        }
        System.out.println("==================================================");

        SpringApplication.run(HireSmartApplication.class, args);
        System.out.println("==================================================");
        System.out.println("🚀 HireSmart AI Backend Started Successfully!");
        System.out.println("🔗 API Base: http://localhost:8080/api");
        System.out.println("==================================================");
    }
}
