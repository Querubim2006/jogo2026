package com.curso.jogo2026.service;

import com.curso.jogo2026.config.RefreshTokenProperties;
import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.domain.MotivoRevogacaoRefreshToken;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.SessaoRefreshToken;
import com.curso.jogo2026.exception.RefreshTokenInvalidoException;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.SessaoRefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessaoAutenticacaoService {
    private static final int BYTES_REFRESH = 32;

    private final ContaAcessoRepository contaRepository;
    private final SessaoRefreshTokenRepository sessaoRepository;
    private final TokenService tokenService;
    private final RefreshTokenProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom;
    private final AuditoriaSegurancaService auditoria;
    private final ProtecaoAutenticacaoService protecaoAutenticacaoService;

    public SessaoAutenticacaoService(ContaAcessoRepository contaRepository,
            SessaoRefreshTokenRepository sessaoRepository, TokenService tokenService,
            RefreshTokenProperties properties, Clock clock, SecureRandom secureRandom,
            AuditoriaSegurancaService auditoria,
            ProtecaoAutenticacaoService protecaoAutenticacaoService) {
        this.contaRepository = contaRepository;
        this.sessaoRepository = sessaoRepository;
        this.tokenService = tokenService;
        this.properties = properties;
        this.clock = clock;
        this.secureRandom = secureRandom;
        this.auditoria = auditoria;
        this.protecaoAutenticacaoService = protecaoAutenticacaoService;
    }

    @Transactional
    public TokensAutenticacao iniciar(Authentication authentication, String enderecoOrigem) {
        ContaAcesso conta = contaRepository.findDetalhadaByLoginIgnoreCase(authentication.getName())
                .orElseThrow(RefreshTokenInvalidoException::new);
        Instant agora = clock.instant();
        TokensAutenticacao tokens = emitirPar(conta, authentication,
                UUID.randomUUID().toString(), agora,
                agora.plus(properties.absoluteExpiration()));
        protecaoAutenticacaoService.registrarSucesso(
                authentication.getName(), conta.getId(), enderecoOrigem);
        return tokens;
    }

    @Transactional(noRollbackFor = RefreshTokenInvalidoException.class)
    public TokensAutenticacao renovar(String refreshToken, String enderecoOrigem) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return falhaRefresh(null, enderecoOrigem);
        }
        String hash = calcularHash(refreshToken);
        SessaoRefreshToken referencia = sessaoRepository.findByTokenHash(hash)
                .orElse(null);
        if (referencia == null) return falhaRefresh(null, enderecoOrigem);

        // Serializa renovações da mesma conta. Assim um replay de geração antiga
        // não corre em paralelo com a rotação do token atual da família.
        Long contaId = referencia.getConta().getId();
        if (contaRepository.buscarPorIdParaAtualizacao(contaId).isEmpty()) {
            return falhaRefresh(contaId, enderecoOrigem);
        }
        SessaoRefreshToken sessao = sessaoRepository.buscarPorHashParaAtualizacao(hash)
                .orElse(null);
        if (sessao == null) return falhaRefresh(contaId, enderecoOrigem);
        Instant agora = clock.instant();

        if (sessao.estaUtilizada()) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.REUTILIZACAO);
            return falhaRefresh(contaId, enderecoOrigem);
        }
        if (sessao.estaRevogada()) {
            return falhaRefresh(contaId, enderecoOrigem);
        }
        if (!agora.isBefore(sessao.getExpiraEm())) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.EXPIRACAO_ABSOLUTA);
            return falhaRefresh(contaId, enderecoOrigem);
        }
        if (sessao.expirouPorInatividade(agora, properties.idleTimeout())) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.INATIVIDADE);
            return falhaRefresh(contaId, enderecoOrigem);
        }

        ContaAcesso conta = contaRepository.findDetalhadaById(sessao.getConta().getId())
                .orElse(null);
        if (conta == null) return falhaRefresh(contaId, enderecoOrigem);
        if (!conta.podeAutenticar()) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.CONTA_INATIVA);
            return falhaRefresh(contaId, enderecoOrigem);
        }

        sessao.marcarUtilizada(agora);
        Authentication authentication = criarAuthentication(conta);
        TokensAutenticacao tokens = emitirPar(conta, authentication,
                sessao.getFamiliaId(), agora, sessao.getExpiraEm());
        auditoria.registrar(TipoEventoSeguranca.REFRESH_SUCESSO,
                conta.getId(), conta.getId(), null, enderecoOrigem);
        return tokens;
    }

    @Transactional
    public void encerrar(String refreshToken, String enderecoOrigem) {
        Long contaId = null;
        if (refreshToken != null && !refreshToken.isBlank()) {
            String hash = calcularHash(refreshToken);
            SessaoRefreshToken referencia = sessaoRepository.findByTokenHash(hash).orElse(null);
            if (referencia != null) {
                contaId = referencia.getConta().getId();
                contaRepository.buscarPorIdParaAtualizacao(contaId);
                Long alvo = contaId;
                sessaoRepository.buscarPorHashParaAtualizacao(hash).ifPresent(sessao ->
                        revogarFamilia(sessao.getFamiliaId(), clock.instant(),
                                MotivoRevogacaoRefreshToken.LOGOUT));
                auditoria.registrar(TipoEventoSeguranca.LOGOUT,
                        contaId, alvo, null, enderecoOrigem);
                return;
            }
        }
        auditoria.registrar(TipoEventoSeguranca.LOGOUT, null, null, null, enderecoOrigem);
    }

    @Transactional
    public void encerrarTodas(String login, String enderecoOrigem) {
        ContaAcesso conta = contaRepository.findDetalhadaByLoginIgnoreCase(login)
                .orElseThrow(RefreshTokenInvalidoException::new);
        contaRepository.buscarPorIdParaAtualizacao(conta.getId());
        Instant agora = clock.instant();
        sessaoRepository.buscarNaoRevogadasDaConta(conta.getId()).forEach(sessao ->
                sessao.revogar(agora, MotivoRevogacaoRefreshToken.LOGOUT_GLOBAL));
        auditoria.registrar(TipoEventoSeguranca.LOGOUT_GLOBAL,
                conta.getId(), conta.getId(), null, enderecoOrigem);
    }

    private TokensAutenticacao falhaRefresh(Long contaId, String enderecoOrigem) {
        auditoria.registrar(TipoEventoSeguranca.REFRESH_FALHA,
                null, contaId, null, enderecoOrigem);
        throw new RefreshTokenInvalidoException();
    }

    private TokensAutenticacao emitirPar(ContaAcesso conta, Authentication authentication,
            String familiaId, Instant agora, Instant expiraAbsolutamenteEm) {
        String refresh = gerarRefreshToken();
        TokenAcesso access = tokenService.emitir(authentication, familiaId);
        sessaoRepository.save(new SessaoRefreshToken(conta, familiaId, calcularHash(refresh),
                agora, agora, expiraAbsolutamenteEm));
        return new TokensAutenticacao(access, refresh, expiraAbsolutamenteEm);
    }

    private void revogarFamilia(String familiaId, Instant agora,
            MotivoRevogacaoRefreshToken motivo) {
        sessaoRepository.findAllByFamiliaId(familiaId)
                .forEach(sessao -> sessao.revogar(agora, motivo));
    }

    private Authentication criarAuthentication(ContaAcesso conta) {
        List<SimpleGrantedAuthority> authorities = conta.getPerfis().stream()
                .map(PerfilAcesso::name)
                .map(perfil -> new SimpleGrantedAuthority("ROLE_" + perfil))
                .toList();
        return UsernamePasswordAuthenticationToken.authenticated(
                conta.getLogin(), null, authorities);
    }

    private String gerarRefreshToken() {
        byte[] bytes = new byte[BYTES_REFRESH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String calcularHash(String refreshToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(refreshToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponível", exception);
        }
    }
}
