package com.ecom.platform.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing // activates @CreatedDate/@LastModifiedDate on BaseEntity
public class JpaConfig {
}
