package com.curso.jogo2026.service;

import java.time.Instant;

public record TokenAcesso(String valor, Instant expiraEm, long duracaoSegundos) { }
