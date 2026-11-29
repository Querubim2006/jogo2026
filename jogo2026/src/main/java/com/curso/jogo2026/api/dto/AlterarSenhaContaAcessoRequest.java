package com.curso.jogo2026.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AlterarSenhaContaAcessoRequest(
        @NotBlank String senhaAtual,
        @NotBlank @Size(min = 12, max = 72) String novaSenha) { }
