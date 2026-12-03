package com.curso.jogo2026.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.refresh-token")
public record RefreshTokenProperties(Duration idleTimeout, Duration absoluteExpiration) {
    public RefreshTokenProperties {
        if (idleTimeout == null || idleTimeout.isZero() || idleTimeout.isNegative()) {
            throw new IllegalArgumentException("Idle timeout deve ser positivo");
        }
        if (absoluteExpiration == null || absoluteExpiration.compareTo(idleTimeout) <= 0) {
            throw new IllegalArgumentException("Expiração absoluta deve ser maior que o idle timeout");
        }
    }
}
