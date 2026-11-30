package com.curso.jogo2026.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 80) @Schema(example = "ana.souza") String login,
        @NotBlank @Size(max = 72) @Schema(example = "frase-secreta-de-teste") String senha) { }
