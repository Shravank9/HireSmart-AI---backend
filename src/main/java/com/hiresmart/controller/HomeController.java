package com.hiresmart.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HomeController {

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @GetMapping("/")
    public ResponseEntity<?> index() {
        return ResponseEntity.ok(Map.of(
            "name", "HireSmart AI API",
            "version", "1.0.0",
            "status", "RUNNING",
            "frontendPortal", frontendUrl,
            "endpoints", Map.of(
                "auth", "/api/auth",
                "jobs", "/api/jobs",
                "h2Console", "/h2-console",
                "swagger", "/swagger-ui.html"
            )
        ));
    }
}
