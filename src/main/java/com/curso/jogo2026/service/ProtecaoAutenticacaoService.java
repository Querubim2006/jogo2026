package com.curso.jogo2026.service;

import com.curso.jogo2026.config.ProtecaoAutenticacaoProperties;
import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.ProtecaoAutenticacao;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.ProtecaoAutenticacaoRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProtecaoAutenticacaoService {
    private final ProtecaoAutenticacaoRepository repository;
    private final ContaAcessoRepository contaRepository;
    private final AuditoriaSegurancaService auditoria;
    private final ProtecaoAutenticacaoProperties properties;
    private final Clock clock;

    public ProtecaoAutenticacaoService(ProtecaoAutenticacaoRepository repository,
            ContaAcessoRepository contaRepository, AuditoriaSegurancaService auditoria,
            ProtecaoAutenticacaoProperties properties, Clock clock) {
        this.repository = repository;
        this.contaRepository = contaRepository;
        this.auditoria = auditoria;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public boolean permitirTentativa(String login, String enderecoOrigem) {
        String chave = calcularChaveLogin(login);
        ProtecaoAutenticacao protecao = repository.buscarParaAtualizacao(chave).orElse(null);
        if (protecao == null || !protecao.estaBloqueada(clock.instant())) return true;

        Long contaId = contaRepository.findByLoginIgnoreCase(normalizar(login))
                .map(ContaAcesso::getId).orElse(null);
        auditoria.registrar(TipoEventoSeguranca.LOGIN_RECUSADO_BLOQUEIO,
                null, contaId, chave, enderecoOrigem);
        return false;
    }

    @Transactional
    public boolean registrarFalha(String login, String enderecoOrigem) {
        String chave = calcularChaveLogin(login);
        repository.criarSeAusente(chave);
        ProtecaoAutenticacao protecao = repository.buscarParaAtualizacao(chave)
                .orElseThrow(() -> new IllegalStateException(
                        "Não foi possível bloquear a linha da proteção de autenticação"));
        Instant agora = clock.instant();
        boolean ativado = protecao.registrarFalha(agora,
                properties.maxFailedAttempts(), properties.failureWindow(),
                properties.lockDuration());
        Long contaId = contaRepository.findByLoginIgnoreCase(normalizar(login))
                .map(ContaAcesso::getId).orElse(null);
        auditoria.registrar(TipoEventoSeguranca.LOGIN_FALHA,
                null, contaId, chave, enderecoOrigem);
        if (ativado) {
            auditoria.registrar(TipoEventoSeguranca.BLOQUEIO_TEMPORARIO_ATIVADO,
                    null, contaId, chave, enderecoOrigem);
        }
        return ativado;
    }

    @Transactional
    public void registrarSucesso(String login, Long contaId, String enderecoOrigem) {
        String chave = calcularChaveLogin(login);
        repository.buscarParaAtualizacao(chave).ifPresent(ProtecaoAutenticacao::registrarSucesso);
        auditoria.registrar(TipoEventoSeguranca.LOGIN_SUCESSO,
                contaId, contaId, chave, enderecoOrigem);
    }

    static String calcularChaveLogin(String login) {
        String normalizado = normalizar(login);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(normalizado.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 indisponível", impossible);
        }
    }

    private static String normalizar(String login) {
        if (login == null) return "";
        return login.trim().toLowerCase(Locale.ROOT);
    }
}
