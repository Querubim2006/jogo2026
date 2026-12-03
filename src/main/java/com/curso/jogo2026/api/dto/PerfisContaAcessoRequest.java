package com.curso.jogo2026.api.dto;

import com.curso.jogo2026.domain.PerfilAcesso;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

@Schema(description = "Perfis que substituirão os perfis atuais da conta")
public record PerfisContaAcessoRequest(
        @NotEmpty(message = "Informe ao menos um perfil")
        Set<PerfilAcesso> perfis) { }
