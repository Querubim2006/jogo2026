package com.curso.jogo2026.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SessaoRefreshTokenTest {
    private static final Instant INICIO = Instant.parse("2026-10-29T12:00:00Z");

    @Test
    void detectaFronteiraDeInatividadeEExpiracaoAbsoluta() {
        SessaoRefreshToken sessao = novaSessao(INICIO.plus(Duration.ofHours(8)));
        assertFalse(sessao.expirouPorInatividade(
                INICIO.plus(Duration.ofMinutes(29)), Duration.ofMinutes(30)));
        assertTrue(sessao.expirouPorInatividade(
                INICIO.plus(Duration.ofMinutes(30)), Duration.ofMinutes(30)));
        assertFalse(sessao.expirouAbsolutamente(INICIO.plus(Duration.ofHours(8)).minusNanos(1)));
        assertTrue(sessao.expirouAbsolutamente(INICIO.plus(Duration.ofHours(8))));
    }

    @Test
    void registraUsoERevogacaoSemApagarEvidencia() {
        SessaoRefreshToken sessao = novaSessao(INICIO.plus(Duration.ofHours(8)));
        Instant usadoEm = INICIO.plusSeconds(10);
        sessao.marcarUtilizada(usadoEm);
        sessao.revogar(usadoEm, MotivoRevogacaoRefreshToken.REUTILIZACAO);

        assertTrue(sessao.estaUtilizada());
        assertTrue(sessao.estaRevogada());
        assertTrue(sessao.getUtilizadaEm().equals(usadoEm));
        assertTrue(sessao.getMotivoRevogacao() == MotivoRevogacaoRefreshToken.REUTILIZACAO);
        assertThrows(IllegalStateException.class, () -> sessao.marcarUtilizada(usadoEm));
    }

    private SessaoRefreshToken novaSessao(Instant absoluta) {
        Pessoa pessoa = new Pessoa("Aluna", "aluna@example.com", "52998224725", LocalDate.now());
        ContaAcesso conta = new ContaAcesso(pessoa, "aluna", "{bcrypt}hash");
        return new SessaoRefreshToken(conta, "familia-1", "a".repeat(64),
                INICIO, INICIO, absoluta);
    }
}
