package com.electronics.backend.config;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HomepageMultipartConfig {

    @Bean
    public MultipartConfigElement homepageMultipartConfigElement() {
        return new MultipartConfigElement(
                "",
                5L * 1024 * 1024,
                6L * 1024 * 1024,
                0
        );
    }
}