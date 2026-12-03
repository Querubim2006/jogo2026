package com.curso.jogo2026.repository;

import com.curso.jogo2026.domain.ProtecaoAutenticacao;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProtecaoAutenticacaoRepository
        extends JpaRepository<ProtecaoAutenticacao, Long> {
    Optional<ProtecaoAutenticacao> findByChaveLogin(String chaveLogin);

    @Modifying
    @Query(value = "INSERT INTO protecao_autenticacao (chave_login, falhas_consecutivas) "
            + "VALUES (:chaveLogin, 0) ON CONFLICT (chave_login) DO NOTHING",
            nativeQuery = true)
    int criarSeAusente(@Param("chaveLogin") String chaveLogin);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProtecaoAutenticacao p where p.chaveLogin = :chaveLogin")
    Optional<ProtecaoAutenticacao> buscarParaAtualizacao(
            @Param("chaveLogin") String chaveLogin);
}
