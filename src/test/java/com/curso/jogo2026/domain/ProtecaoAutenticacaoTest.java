package com.curso.jogo2026.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.curso.jogo2026.config.ProtecaoAutenticacaoProperties;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProtecaoAutenticacaoTest {
    private static final Instant INICIO = Instant.parse("2026-10-29T12:00:00Z");

    @Test
    void ativaBloqueioNaQuintaFalhaELiberaExatamenteNoLimite() {
        ProtecaoAutenticacao protecao = novaProtecao();
        for (int tentativa = 1; tentativa < 5; tentativa++) {
            assertFalse(protecao.registrarFalha(INICIO, 5,
                    Duration.ofMinutes(15), Duration.ofMinutes(15)));
        }
        assertTrue(protecao.registrarFalha(INICIO, 5,
                Duration.ofMinutes(15), Duration.ofMinutes(15)));
        assertTrue(protecao.estaBloqueada(INICIO.plus(Duration.ofMinutes(15)).minusNanos(1)));
        assertFalse(protecao.estaBloqueada(INICIO.plus(Duration.ofMinutes(15))));
    }

    @Test
    void reiniciaContagemQuandoJanelaExpiraELimpaTudoNoSucesso() {
        ProtecaoAutenticacao protecao = novaProtecao();
        for (int i = 0; i < 4; i++) {
            protecao.registrarFalha(INICIO, 5,
                    Duration.ofMinutes(15), Duration.ofMinutes(15));
        }
        protecao.registrarFalha(INICIO.plus(Duration.ofMinutes(15)), 5,
                Duration.ofMinutes(15), Duration.ofMinutes(15));
        assertEquals(1, protecao.getFalhasConsecutivas());
        protecao.registrarSucesso();
        assertEquals(0, protecao.getFalhasConsecutivas());
        assertEquals(null, protecao.getJanelaIniciadaEm());
        assertEquals(null, protecao.getBloqueadaAte());
    }

    @Test
    void exigeHashDeLoginComFormatoSha256() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProtecaoAutenticacao("login-em-texto"));
    }

    @Test
    void eventoRejeitaHashInvalidoEQuebraDeLinhaNaOrigem() {
        assertThrows(IllegalArgumentException.class, () -> new EventoSeguranca(
                TipoEventoSeguranca.LOGIN_FALHA, INICIO, null, null,
                "login-em-texto", "127.0.0.1"));
        assertThrows(IllegalArgumentException.class, () -> new EventoSeguranca(
                TipoEventoSeguranca.LOGIN_FALHA, INICIO, null, null,
                null, "127.0.0.1\nLOGIN_SUCESSO"));
        assertThrows(IllegalArgumentException.class, () -> new EventoSeguranca(
                TipoEventoSeguranca.LOGIN_FALHA, INICIO, null, null,
                null, "a".repeat(46)));
    }

    @Test
    void rejeitaConfiguracaoInvalida() {
        assertThrows(IllegalArgumentException.class, () ->
                new ProtecaoAutenticacaoProperties(0, Duration.ofMinutes(15), Duration.ofMinutes(15)));
        assertThrows(IllegalArgumentException.class, () ->
                new ProtecaoAutenticacaoProperties(5, Duration.ZERO, Duration.ofMinutes(15)));
        assertThrows(IllegalArgumentException.class, () ->
                new ProtecaoAutenticacaoProperties(5, Duration.ofMinutes(15), Duration.ZERO));
    }

    private ProtecaoAutenticacao novaProtecao() {
        return new ProtecaoAutenticacao("a".repeat(64));
    }
}
