package com.hiresmart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class HireSmartApplication {
    public static void main(String[] args) {
        SpringApplication.run(HireSmartApplication.class, args);
    }
}
