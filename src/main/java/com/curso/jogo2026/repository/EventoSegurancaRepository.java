package com.curso.jogo2026.repository;

import com.curso.jogo2026.domain.EventoSeguranca;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoSegurancaRepository extends JpaRepository<EventoSeguranca, Long> {
    long countByTipoAndIdentificadorHash(
            TipoEventoSeguranca tipo, String identificadorHash);

    Page<EventoSeguranca> findAllByOrderByOcorridoEmDescIdDesc(Pageable pageable);

    Page<EventoSeguranca> findByTipoOrderByOcorridoEmDescIdDesc(
            TipoEventoSeguranca tipo, Pageable pageable);
}
