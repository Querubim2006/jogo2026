package com.curso.jogo2026.config;

import java.security.SecureRandom;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RefreshTokenConfig {
    @Bean
    SecureRandom refreshTokenSecureRandom() {
        return new SecureRandom();
    }
}
