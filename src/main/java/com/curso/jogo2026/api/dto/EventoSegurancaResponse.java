package com.curso.jogo2026.api.dto;

import com.curso.jogo2026.domain.TipoEventoSeguranca;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Evento de segurança sem identificador de login ou credenciais")
public record EventoSegurancaResponse(
        Long id,
        TipoEventoSeguranca tipo,
        Instant ocorridoEm,
        Long atorContaId,
        Long alvoContaId,
        String enderecoOrigem) {
    public static EventoSegurancaResponse de(com.curso.jogo2026.domain.EventoSeguranca evento) {
        return new EventoSegurancaResponse(evento.getId(), evento.getTipo(),
                evento.getOcorridoEm(), evento.getAtorContaId(),
                evento.getAlvoContaId(), evento.getEnderecoOrigem());
    }
}
