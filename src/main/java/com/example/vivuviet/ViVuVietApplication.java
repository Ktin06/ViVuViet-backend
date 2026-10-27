package com.example.vivuviet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ViVuVietApplication {

    public static void main(String[] args) {
        SpringApplication.run(ViVuVietApplication.class, args);
    }
}
