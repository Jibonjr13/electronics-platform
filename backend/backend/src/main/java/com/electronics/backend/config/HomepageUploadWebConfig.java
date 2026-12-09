package com.electronics.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
public class HomepageUploadWebConfig implements WebMvcConfigurer {

    @Value("${HOMEPAGE_UPLOAD_DIR:uploads/homepage}")
    private String uploadDirectory;

    @Value("${PROFILE_UPLOAD_DIR:uploads/profile}")
    private String profileUploadDirectory;

    @Value("${MARKETPLACE_UPLOAD_DIR:uploads/marketplace}")
    private String marketplaceUploadDirectory;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize()
                .toUri()
                .toString();

        registry.addResourceHandler("/uploads/homepage/**")
                .addResourceLocations(location);

        String profileLocation = Paths.get(profileUploadDirectory)
                .toAbsolutePath()
                .normalize()
                .toUri()
                .toString();
        registry.addResourceHandler("/uploads/profile/**")
                .addResourceLocations(profileLocation);

        String marketplaceLocation = Paths.get(marketplaceUploadDirectory)
                .toAbsolutePath()
                .normalize()
                .toUri()
                .toString();
        registry.addResourceHandler("/uploads/marketplace/**")
                .addResourceLocations(marketplaceLocation);
    }
}