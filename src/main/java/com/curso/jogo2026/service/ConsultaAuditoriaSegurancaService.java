package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.EventoSeguranca;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.repository.EventoSegurancaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaAuditoriaSegurancaService {
    private final EventoSegurancaRepository repository;

    public ConsultaAuditoriaSegurancaService(EventoSegurancaRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public Page<EventoSeguranca> consultar(TipoEventoSeguranca tipo, Pageable pageable) {
        if (tipo == null) return repository.findAllByOrderByOcorridoEmDescIdDesc(pageable);
        return repository.findByTipoOrderByOcorridoEmDescIdDesc(tipo, pageable);
    }
}
