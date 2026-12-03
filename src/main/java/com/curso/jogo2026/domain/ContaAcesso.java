package com.curso.jogo2026.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.Objects;

@Entity
@Table(name = "conta_acesso", uniqueConstraints =
        @UniqueConstraint(name = "uk_conta_acesso_pessoa", columnNames = "pessoa_id"))
public class ContaAcesso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false, unique = true)
    private Pessoa pessoa;

    @Column(nullable = false, length = 80)
    private String login;

    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusContaAcesso status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "conta_acesso_perfil",
            joinColumns = @JoinColumn(name = "conta_acesso_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "perfil", nullable = false, length = 30)
    private Set<PerfilAcesso> perfis = new LinkedHashSet<>();

    protected ContaAcesso() { }

    public ContaAcesso(Pessoa pessoa, String login, String senhaHash) {
        if (pessoa == null) throw new IllegalArgumentException("Pessoa é obrigatória");
        this.pessoa = pessoa;
        this.login = normalizarLogin(login);
        if (senhaHash == null || senhaHash.isBlank()) {
            throw new IllegalArgumentException("Hash da senha é obrigatório");
        }
        this.senhaHash = senhaHash;
        this.status = StatusContaAcesso.ATIVA;
        this.perfis.add(PerfilAcesso.OPERADOR);
    }

    private static String normalizarLogin(String login) {
        if (login == null || login.isBlank()) throw new IllegalArgumentException("Login é obrigatório");
        return login.trim().toLowerCase(Locale.ROOT);
    }

    public boolean podeAutenticar() {
        return status == StatusContaAcesso.ATIVA && pessoa.getStatus() == Status.ATIVO;
    }

    public void alterarSenha(String novoHash) {
        if (novoHash == null || novoHash.isBlank()) {
            throw new IllegalArgumentException("Hash da senha é obrigatório");
        }
        this.senhaHash = novoHash;
    }

    public void bloquear() { this.status = StatusContaAcesso.BLOQUEADA; }
    public void ativar() { this.status = StatusContaAcesso.ATIVA; }

    public void substituirPerfis(Set<PerfilAcesso> novosPerfis) {
        if (novosPerfis == null || novosPerfis.isEmpty()
                || novosPerfis.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Informe ao menos um perfil válido");
        }
        perfis.clear();
        perfis.addAll(novosPerfis);
    }

    public boolean possuiPerfil(PerfilAcesso perfil) {
        return perfis.contains(perfil);
    }

    public Long getId() { return id; }
    public Pessoa getPessoa() { return pessoa; }
    public String getLogin() { return login; }
    public String getSenhaHash() { return senhaHash; }
    public StatusContaAcesso getStatus() { return status; }
    public Set<PerfilAcesso> getPerfis() { return Set.copyOf(perfis); }
}
