package com.oet.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Sender and branding details used by transactional emails.
 */
@Validated
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
        @NotBlank String from,
        @NotBlank String siteName,
        @NotBlank String supportEmail,
        @NotBlank String websiteUrl,
        @NotBlank String loginUrl
) {
}
