package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.EventoSeguranca;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.repository.EventoSegurancaRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditoriaSegurancaService {
    private final EventoSegurancaRepository repository;
    private final Clock clock;

    public AuditoriaSegurancaService(EventoSegurancaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public EventoSeguranca registrar(TipoEventoSeguranca tipo, Long atorContaId,
            Long alvoContaId, String identificadorHash, String enderecoOrigem) {
        return repository.save(new EventoSeguranca(tipo, clock.instant(), atorContaId,
                alvoContaId, identificadorHash, enderecoOrigem));
    }
}
