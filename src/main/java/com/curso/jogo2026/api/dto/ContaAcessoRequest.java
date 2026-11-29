package com.curso.jogo2026.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criar a conta de acesso inicial de uma pessoa")
public record ContaAcessoRequest(
        @NotNull Long pessoaId,
        @NotBlank @Size(min = 3, max = 80)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$")
        @Schema(example = "ana.souza") String login,
        @NotBlank @Size(min = 12, max = 72)
        @Schema(example = "frase-secreta-com-12-caracteres") String senha) { }
