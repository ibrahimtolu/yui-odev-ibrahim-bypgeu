package com.yui.finance.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables automatic population of JPA auditing fields such as createdAt and updatedAt.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
