package com.curso.jogo2026.api.controller;

import com.curso.jogo2026.api.dto.AlterarSenhaContaAcessoRequest;
import com.curso.jogo2026.api.dto.ContaAcessoRequest;
import com.curso.jogo2026.api.dto.ContaAcessoResponse;
import com.curso.jogo2026.api.dto.PerfisContaAcessoRequest;
import com.curso.jogo2026.api.dto.StatusContaAcessoRequest;
import com.curso.jogo2026.api.mapper.ContaAcessoMapper;
import com.curso.jogo2026.service.ContaAcessoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contas-acesso")
@Tag(name = "Contas de acesso", description = "Credenciais associadas a pessoas")
public class ContaAcessoController {
    private final ContaAcessoService service;
    private final ContaAcessoMapper mapper;

    public ContaAcessoController(ContaAcessoService service, ContaAcessoMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Criar conta OPERADOR", description = "Operação reservada ao perfil ADMINISTRADOR; armazena somente hash da senha.")
    public ResponseEntity<ContaAcessoResponse> cadastrar(
            @Valid @RequestBody ContaAcessoRequest request) {
        var conta = service.cadastrar(request.pessoaId(), request.login(), request.senha());
        return ResponseEntity.created(URI.create("/api/contas-acesso/" + conta.getId()))
                .body(mapper.toResponse(conta));
    }

    @GetMapping("/me")
    @Operation(summary = "Consultar a própria conta")
    public ContaAcessoResponse minhaConta(Authentication authentication) {
        return mapper.toResponse(service.buscarPorLogin(authentication.getName()));
    }

    @PutMapping("/me/senha")
    @Operation(summary = "Alterar a própria senha")
    public ResponseEntity<Void> alterarSenha(
            Authentication authentication,
            @Valid @RequestBody AlterarSenhaContaAcessoRequest request) {
        service.alterarSenha(authentication.getName(), request.senhaAtual(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/perfis")
    @Operation(summary = "Alterar perfis de uma conta", description = "Operação reservada ao perfil ADMINISTRADOR.")
    public ContaAcessoResponse alterarPerfis(
            @PathVariable Long id,
            @Valid @RequestBody PerfisContaAcessoRequest request) {
        return mapper.toResponse(service.alterarPerfis(id, request.perfis()));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Ativar ou bloquear uma conta", description = "Operação reservada ao perfil ADMINISTRADOR. O último administrador ativo não pode ser bloqueado.")
    public ContaAcessoResponse alterarStatus(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody StatusContaAcessoRequest request) {
        return mapper.toResponse(service.alterarStatus(id, request.status(), authentication.getName()));
    }
}
