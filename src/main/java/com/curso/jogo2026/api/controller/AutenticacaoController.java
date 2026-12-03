package com.curso.jogo2026.api.controller;

import com.curso.jogo2026.api.dto.LoginRequest;
import com.curso.jogo2026.api.dto.RefreshTokenRequest;
import com.curso.jogo2026.api.dto.TokenResponse;
import com.curso.jogo2026.service.AutenticacaoService;
import com.curso.jogo2026.service.SessaoAutenticacaoService;
import com.curso.jogo2026.service.TokensAutenticacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/autenticacao")
@Tag(name = "Autenticação", description = "Emissão de access token JWT")
public class AutenticacaoController {
    private final AutenticacaoService service;
    private final SessaoAutenticacaoService sessaoService;

    public AutenticacaoController(AutenticacaoService service,
            SessaoAutenticacaoService sessaoService) {
        this.service = service;
        this.sessaoService = sessaoService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Autenticar e emitir Bearer Token")
    public TokenResponse login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        return resposta(service.autenticar(request.login(), request.senha(),
                servletRequest.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Rotacionar refresh token e renovar access token")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Novo par de tokens"),
            @ApiResponse(responseCode = "401", description = "Refresh token inválido ou expirado")})
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest) {
        return resposta(sessaoService.renovar(request.refreshToken(), servletRequest.getRemoteAddr()));
    }

    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(summary = "Encerrar a família de refresh tokens da sessão")
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Sessão encerrada")})
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest) {
        sessaoService.encerrar(request.refreshToken(), servletRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-todos")
    @Operation(summary = "Encerrar todas as sessões renováveis da conta autenticada")
    @ApiResponses({@ApiResponse(responseCode = "204", description = "Sessões encerradas"),
            @ApiResponse(responseCode = "401", description = "Access token ausente ou inválido")})
    public ResponseEntity<Void> logoutTodos(Authentication authentication,
            HttpServletRequest servletRequest) {
        sessaoService.encerrarTodas(authentication.getName(), servletRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    private TokenResponse resposta(TokensAutenticacao tokens) {
        return new TokenResponse(tokens.access().valor(), "Bearer",
                tokens.access().duracaoSegundos(), tokens.access().expiraEm(),
                tokens.refreshToken(), tokens.refreshTokenExpiraEm());
    }
}
