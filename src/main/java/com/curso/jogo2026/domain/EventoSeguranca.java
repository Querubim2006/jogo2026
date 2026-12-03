package com.curso.jogo2026.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "evento_seguranca")
public class EventoSeguranca {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoEventoSeguranca tipo;

    @Column(name = "ocorrido_em", nullable = false)
    private Instant ocorridoEm;

    @Column(name = "ator_conta_id")
    private Long atorContaId;

    @Column(name = "alvo_conta_id")
    private Long alvoContaId;

    @Column(name = "identificador_hash", length = 64)
    private String identificadorHash;

    @Column(name = "endereco_origem", length = 45)
    private String enderecoOrigem;

    protected EventoSeguranca() { }

    public EventoSeguranca(TipoEventoSeguranca tipo, Instant ocorridoEm,
            Long atorContaId, Long alvoContaId, String identificadorHash,
            String enderecoOrigem) {
        if (tipo == null || ocorridoEm == null) {
            throw new IllegalArgumentException("Tipo e instante do evento são obrigatórios");
        }
        if (identificadorHash != null && !identificadorHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Identificador de auditoria inválido");
        }
        this.enderecoOrigem = validarOrigem(enderecoOrigem);
        this.tipo = tipo;
        this.ocorridoEm = ocorridoEm;
        this.atorContaId = atorContaId;
        this.alvoContaId = alvoContaId;
        this.identificadorHash = identificadorHash;
    }

    private static String validarOrigem(String origem) {
        if (origem == null || origem.isBlank()) return null;
        if (origem.length() > 45 || origem.contains("\r") || origem.contains("\n")) {
            throw new IllegalArgumentException("Endereço de origem inválido");
        }
        return origem;
    }

    public Long getId() { return id; }
    public TipoEventoSeguranca getTipo() { return tipo; }
    public Instant getOcorridoEm() { return ocorridoEm; }
    public Long getAtorContaId() { return atorContaId; }
    public Long getAlvoContaId() { return alvoContaId; }
    public String getIdentificadorHash() { return identificadorHash; }
    public String getEnderecoOrigem() { return enderecoOrigem; }
}
