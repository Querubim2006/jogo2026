package com.curso.jogo2026.repository;

import com.curso.jogo2026.domain.ContaAcesso;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Status;
import com.curso.jogo2026.domain.StatusContaAcesso;

public interface ContaAcessoRepository extends JpaRepository<ContaAcesso, Long> {
    boolean existsByLoginIgnoreCase(String login);
    boolean existsByPessoaId(Long pessoaId);

    @EntityGraph(attributePaths = {"pessoa", "perfis"})
    Optional<ContaAcesso> findByPessoaId(Long pessoaId);

    @EntityGraph(attributePaths = {"pessoa", "perfis"})
    Optional<ContaAcesso> findByLoginIgnoreCase(String login);

    @EntityGraph(attributePaths = {"pessoa", "perfis"})
    Optional<ContaAcesso> findDetalhadaById(Long id);

    @Query("select count(distinct c.id) from ContaAcesso c join c.perfis p "
            + "where p = :perfil and c.status = :status and c.pessoa.status = :pessoaStatus")
    long contarContasAtivasComPerfil(
            @Param("perfil") PerfilAcesso perfil,
            @Param("status") StatusContaAcesso status,
            @Param("pessoaStatus") Status pessoaStatus);

    java.util.Optional<ContaAcesso> findDetalhadaByLoginIgnoreCase(String login);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContaAcesso c where c.id = :id")
    java.util.Optional<ContaAcesso> buscarPorIdParaAtualizacao(@Param("id") Long id);
}
