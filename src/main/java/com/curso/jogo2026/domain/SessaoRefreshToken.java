package com.curso.jogo2026.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "sessao_refresh_token")
public class SessaoRefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_acesso_id", nullable = false)
    private ContaAcesso conta;

    @Column(name = "familia_id", nullable = false, length = 36)
    private String familiaId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "ultima_atividade_em", nullable = false)
    private Instant ultimaAtividadeEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "utilizada_em")
    private Instant utilizadaEm;

    @Column(name = "revogada_em")
    private Instant revogadaEm;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_revogacao", length = 30)
    private MotivoRevogacaoRefreshToken motivoRevogacao;

    protected SessaoRefreshToken() { }

    public SessaoRefreshToken(ContaAcesso conta, String familiaId, String tokenHash,
            Instant criadaEm, Instant ultimaAtividadeEm, Instant expiraEm) {
        if (conta == null || familiaId == null || familiaId.isBlank()
                || tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")
                || criadaEm == null || ultimaAtividadeEm == null || expiraEm == null
                || !expiraEm.isAfter(criadaEm)) {
            throw new IllegalArgumentException("Dados da sessão refresh são inválidos");
        }
        this.conta = conta;
        this.familiaId = familiaId;
        this.tokenHash = tokenHash;
        this.criadaEm = criadaEm;
        this.ultimaAtividadeEm = ultimaAtividadeEm;
        this.expiraEm = expiraEm;
    }

    public boolean estaUtilizada() { return utilizadaEm != null; }
    public boolean estaRevogada() { return revogadaEm != null; }

    public boolean expirouPorInatividade(Instant agora, Duration limite) {
        return !agora.isBefore(ultimaAtividadeEm.plus(limite));
    }

    public boolean expirouAbsolutamente(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    public void marcarUtilizada(Instant agora) {
        if (utilizadaEm != null) throw new IllegalStateException("Refresh token já utilizado");
        utilizadaEm = agora;
    }

    public void revogar(Instant agora, MotivoRevogacaoRefreshToken motivo) {
        if (revogadaEm == null) {
            revogadaEm = agora;
            motivoRevogacao = motivo;
        }
    }

    public Long getId() { return id; }
    public ContaAcesso getConta() { return conta; }
    public String getFamiliaId() { return familiaId; }
    public String getTokenHash() { return tokenHash; }
    public Instant getCriadaEm() { return criadaEm; }
    public Instant getUltimaAtividadeEm() { return ultimaAtividadeEm; }
    public Instant getExpiraEm() { return expiraEm; }
    public Instant getUtilizadaEm() { return utilizadaEm; }
    public Instant getRevogadaEm() { return revogadaEm; }
    public MotivoRevogacaoRefreshToken getMotivoRevogacao() { return motivoRevogacao; }
}
