package com.curso.jogo2026.api.controller;

import com.curso.jogo2026.api.dto.LoginRequest;
import com.curso.jogo2026.api.dto.TokenResponse;
import com.curso.jogo2026.service.AutenticacaoService;
import com.curso.jogo2026.service.TokenAcesso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/autenticacao")
@Tag(name = "Autenticação", description = "Emissão de access token JWT")
public class AutenticacaoController {
    private final AutenticacaoService service;

    public AutenticacaoController(AutenticacaoService service) {
        this.service = service;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Autenticar e emitir Bearer Token")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        TokenAcesso token = service.autenticar(request.login(), request.senha());
        return new TokenResponse(token.valor(), "Bearer", token.duracaoSegundos(), token.expiraEm());
    }
}
