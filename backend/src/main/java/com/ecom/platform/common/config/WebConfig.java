package com.ecom.platform.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * WHY this mapping is needed: FileStorageService writes files to a local
 * folder on disk (e.g. ./uploads/abc123.jpg), but that folder is OUTSIDE
 * the compiled application's classpath/resources - Spring doesn't serve
 * arbitrary filesystem paths as web content by default. This registers
 * an explicit URL prefix (/uploads/**) that maps to that folder, making
 * "/uploads/abc123.jpg" in a browser actually return the file's bytes.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadPath = "file:" + System.getProperty("user.dir") + "/" + uploadDir + "/";
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadPath);
    }
}