package com.curso.jogo2026.service;

import com.curso.jogo2026.config.JwtProperties;
import com.curso.jogo2026.config.RefreshTokenProperties;
import com.curso.jogo2026.domain.ContaAcesso;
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

    public SessaoAutenticacaoService(ContaAcessoRepository contaRepository,
            SessaoRefreshTokenRepository sessaoRepository, TokenService tokenService,
            RefreshTokenProperties properties, Clock clock, SecureRandom secureRandom) {
        this.contaRepository = contaRepository;
        this.sessaoRepository = sessaoRepository;
        this.tokenService = tokenService;
        this.properties = properties;
        this.clock = clock;
        this.secureRandom = secureRandom;
    }

    @Transactional
    public TokensAutenticacao iniciar(Authentication authentication) {
        ContaAcesso conta = contaRepository.findDetalhadaByLoginIgnoreCase(authentication.getName())
                .orElseThrow(RefreshTokenInvalidoException::new);
        Instant agora = clock.instant();
        return emitirPar(conta, authentication, UUID.randomUUID().toString(), agora,
                agora.plus(properties.absoluteExpiration()));
    }

    @Transactional(noRollbackFor = RefreshTokenInvalidoException.class)
    public TokensAutenticacao renovar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new RefreshTokenInvalidoException();
        }
        String hash = calcularHash(refreshToken);
        SessaoRefreshToken referencia = sessaoRepository.findByTokenHash(hash)
                .orElseThrow(RefreshTokenInvalidoException::new);

        // Serializa renovações da mesma conta. Assim um replay de geração antiga
        // não corre em paralelo com a rotação do token atual da família.
        contaRepository.buscarPorIdParaAtualizacao(referencia.getConta().getId())
                .orElseThrow(RefreshTokenInvalidoException::new);
        SessaoRefreshToken sessao = sessaoRepository.buscarPorHashParaAtualizacao(hash)
                .orElseThrow(RefreshTokenInvalidoException::new);
        Instant agora = clock.instant();

        if (sessao.estaUtilizada()) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.REUTILIZACAO);
            throw new RefreshTokenInvalidoException();
        }
        if (sessao.estaRevogada()) {
            throw new RefreshTokenInvalidoException();
        }
        if (!agora.isBefore(sessao.getExpiraEm())) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.EXPIRACAO_ABSOLUTA);
            throw new RefreshTokenInvalidoException();
        }
        if (sessao.expirouPorInatividade(agora, properties.idleTimeout())) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.INATIVIDADE);
            throw new RefreshTokenInvalidoException();
        }

        ContaAcesso conta = contaRepository.findDetalhadaById(sessao.getConta().getId())
                .orElseThrow(RefreshTokenInvalidoException::new);
        if (!conta.podeAutenticar()) {
            revogarFamilia(sessao.getFamiliaId(), agora,
                    MotivoRevogacaoRefreshToken.CONTA_INATIVA);
            throw new RefreshTokenInvalidoException();
        }

        sessao.marcarUtilizada(agora);
        Authentication authentication = criarAuthentication(conta);
        return emitirPar(conta, authentication, sessao.getFamiliaId(), agora,
                sessao.getExpiraEm());
    }

    @Transactional
    public void encerrar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        String hash = calcularHash(refreshToken);
        SessaoRefreshToken referencia = sessaoRepository.findByTokenHash(hash).orElse(null);
        if (referencia == null) return;
        contaRepository.buscarPorIdParaAtualizacao(referencia.getConta().getId());
        sessaoRepository.buscarPorHashParaAtualizacao(hash).ifPresent(sessao ->
                revogarFamilia(sessao.getFamiliaId(), clock.instant(),
                        MotivoRevogacaoRefreshToken.LOGOUT));
    }

    @Transactional
    public void encerrarTodas(String login) {
        ContaAcesso conta = contaRepository.findDetalhadaByLoginIgnoreCase(login)
                .orElseThrow(RefreshTokenInvalidoException::new);
        contaRepository.buscarPorIdParaAtualizacao(conta.getId());
        Instant agora = clock.instant();
        sessaoRepository.buscarNaoRevogadasDaConta(conta.getId()).forEach(sessao ->
                sessao.revogar(agora, MotivoRevogacaoRefreshToken.LOGOUT_GLOBAL));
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
