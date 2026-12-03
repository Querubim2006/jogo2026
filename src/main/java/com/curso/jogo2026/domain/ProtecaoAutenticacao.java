package com.curso.jogo2026.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "protecao_autenticacao")
public class ProtecaoAutenticacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chave_login", nullable = false, unique = true, length = 64)
    private String chaveLogin;

    @Column(name = "falhas_consecutivas", nullable = false)
    private int falhasConsecutivas;

    @Column(name = "janela_iniciada_em")
    private Instant janelaIniciadaEm;

    @Column(name = "bloqueada_ate")
    private Instant bloqueadaAte;

    protected ProtecaoAutenticacao() { }

    public ProtecaoAutenticacao(String chaveLogin) {
        if (chaveLogin == null || !chaveLogin.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Chave de login deve ser um SHA-256 hexadecimal");
        }
        this.chaveLogin = chaveLogin;
    }

    public boolean estaBloqueada(Instant agora) {
        return bloqueadaAte != null && agora.isBefore(bloqueadaAte);
    }

    public boolean registrarFalha(Instant agora, int maximoTentativas,
            Duration janela, Duration duracaoBloqueio) {
        if (agora == null || maximoTentativas < 1 || janela == null || janela.isZero()
                || janela.isNegative() || duracaoBloqueio == null
                || duracaoBloqueio.isZero() || duracaoBloqueio.isNegative()) {
            throw new IllegalArgumentException("Parâmetros da política de autenticação inválidos");
        }
        if (janelaIniciadaEm == null || !agora.isBefore(janelaIniciadaEm.plus(janela))) {
            falhasConsecutivas = 0;
            janelaIniciadaEm = agora;
        }
        if (bloqueadaAte != null && !agora.isBefore(bloqueadaAte)) {
            bloqueadaAte = null;
        }
        falhasConsecutivas++;
        if (falhasConsecutivas >= maximoTentativas) {
            bloqueadaAte = agora.plus(duracaoBloqueio);
            return true;
        }
        return false;
    }

    public void registrarSucesso() {
        falhasConsecutivas = 0;
        janelaIniciadaEm = null;
        bloqueadaAte = null;
    }

    public Long getId() { return id; }
    public String getChaveLogin() { return chaveLogin; }
    public int getFalhasConsecutivas() { return falhasConsecutivas; }
    public Instant getJanelaIniciadaEm() { return janelaIniciadaEm; }
    public Instant getBloqueadaAte() { return bloqueadaAte; }
}
