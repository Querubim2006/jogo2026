package com.curso.jogo2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.repository.EventoSegurancaRepository;
import com.curso.jogo2026.repository.ProtecaoAutenticacaoRepository;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ProtecaoAutenticacaoConcorrenciaTest {
    @Autowired ProtecaoAutenticacaoService service;
    @Autowired ProtecaoAutenticacaoRepository protecaoRepository;
    @Autowired EventoSegurancaRepository eventoRepository;

    @Test
    void duasFalhasConcorrentesNaoPerdemIncrementoNemDuplicamBloqueio() throws Exception {
        String login = "concorrencia." + UUID.randomUUID();
        String origem = "127.0.0.1";
        for (int i = 0; i < 3; i++) service.registrarFalha(login, origem);
        assertTrue(service.permitirTentativa(login, origem));
        assertTrue(service.permitirTentativa(login, origem));

        CountDownLatch prontos = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> primeira = pool.submit(() -> {
                prontos.countDown();
                iniciar.await();
                return service.registrarFalha(login, origem);
            });
            Future<Boolean> segunda = pool.submit(() -> {
                prontos.countDown();
                iniciar.await();
                return service.registrarFalha(login, origem);
            });
            assertTrue(prontos.await(5, TimeUnit.SECONDS));
            iniciar.countDown();
            primeira.get(20, TimeUnit.SECONDS);
            segunda.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        String chave = ProtecaoAutenticacaoService.calcularChaveLogin(login);
        assertEquals(5, protecaoRepository.findByChaveLogin(chave).orElseThrow()
                .getFalhasConsecutivas());
        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.BLOQUEIO_TEMPORARIO_ATIVADO, chave));
    }
}
