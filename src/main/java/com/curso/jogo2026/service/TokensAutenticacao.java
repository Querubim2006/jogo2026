package com.curso.jogo2026.service;

import java.time.Instant;

public record TokensAutenticacao(
        TokenAcesso access,
        String refreshToken,
        Instant refreshTokenExpiraEm) { }
