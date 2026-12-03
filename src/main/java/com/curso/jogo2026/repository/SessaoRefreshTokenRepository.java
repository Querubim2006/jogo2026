package com.curso.jogo2026.repository;

import com.curso.jogo2026.domain.SessaoRefreshToken;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessaoRefreshTokenRepository extends JpaRepository<SessaoRefreshToken, Long> {
    Optional<SessaoRefreshToken> findByTokenHash(String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SessaoRefreshToken s where s.tokenHash = :hash")
    Optional<SessaoRefreshToken> buscarPorHashParaAtualizacao(@Param("hash") String hash);

    List<SessaoRefreshToken> findAllByFamiliaId(String familiaId);

    @Query("select s from SessaoRefreshToken s where s.conta.id = :contaId and s.revogadaEm is null")
    List<SessaoRefreshToken> buscarNaoRevogadasDaConta(@Param("contaId") Long contaId);
}
