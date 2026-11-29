package com.curso.jogo2026.repository;

import com.curso.jogo2026.domain.ContaAcesso;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContaAcessoRepository extends JpaRepository<ContaAcesso, Long> {
    boolean existsByLoginIgnoreCase(String login);
    boolean existsByPessoaId(Long pessoaId);

    @EntityGraph(attributePaths = {"pessoa", "perfis"})
    Optional<ContaAcesso> findByLoginIgnoreCase(String login);
}
