
package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.Desenvolvedora;
import com.curso.jogo2026.exception.RecursoDuplicadoException;
import com.curso.jogo2026.exception.RecursoEmUsoException;
import com.curso.jogo2026.exception.RecursoNaoEncontradoException;
import com.curso.jogo2026.repository.DesenvolvedoraRepository;
import com.curso.jogo2026.repository.JogoRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@Service
public class DesenvolvedoraService {

    private final DesenvolvedoraRepository desenvolvedoraRepository;
    private final JogoRepository jogoRepository;

    public DesenvolvedoraService(
            DesenvolvedoraRepository desenvolvedoraRepository,
            JogoRepository jogoRepository
    ) {
        this.desenvolvedoraRepository = desenvolvedoraRepository;
        this.jogoRepository = jogoRepository;
    }

    @Transactional
    public Desenvolvedora salvar(Desenvolvedora desenvolvedora) {
        if (desenvolvedoraRepository.existsByCnpj(
                desenvolvedora.getCnpj()
        )) {
            throw new RecursoDuplicadoException(
                    "Já existe uma desenvolvedora cadastrada com este CNPJ."
            );
        }

        return desenvolvedoraRepository.save(desenvolvedora);
    }

    @Transactional(readOnly = true)
    public List<Desenvolvedora> listarTodas() {
        return desenvolvedoraRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Desenvolvedora buscarPorId(Long id) {
        return desenvolvedoraRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Desenvolvedora não encontrada com o ID: " + id
                        )
                );
    }

    @Transactional
    public Desenvolvedora alterar(
            Long id,
            String nomeFantasia,
            String cnpj
    ) {
        Desenvolvedora desenvolvedora = desenvolvedoraRepository
                .findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Desenvolvedora não encontrada com o ID: " + id
                        )
                );

        String cnpjLimpo = cnpj.replaceAll("\\D", "");

        if (!desenvolvedora.getCnpj().equals(cnpjLimpo)
                && desenvolvedoraRepository.existsByCnpj(cnpjLimpo)) {
            throw new RecursoDuplicadoException(
                    "Já existe uma desenvolvedora cadastrada com este CNPJ."
            );
        }

        desenvolvedora.alterarNomeFantasia(nomeFantasia);
        desenvolvedora.alterarCnpj(cnpj);

        return desenvolvedora;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public void excluir(Long id) {
        Desenvolvedora desenvolvedora = desenvolvedoraRepository
                .findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Desenvolvedora não encontrada com o ID: " + id
                        )
                );

        if (jogoRepository.existsByDesenvolvedoraId(id)) {
            throw new RecursoEmUsoException(
                    "Desenvolvedora não pode ser excluída porque possui jogos associados"
            );
        }

        desenvolvedoraRepository.delete(desenvolvedora);
        desenvolvedoraRepository.flush();
    }
}
