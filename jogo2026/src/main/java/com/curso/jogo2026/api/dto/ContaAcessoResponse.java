package com.curso.jogo2026.api.dto;

import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.StatusContaAcesso;
import java.util.Set;

public record ContaAcessoResponse(
        Long id,
        Long pessoaId,
        String nomePessoa,
        String login,
        StatusContaAcesso status,
        Set<PerfilAcesso> perfis) { }
