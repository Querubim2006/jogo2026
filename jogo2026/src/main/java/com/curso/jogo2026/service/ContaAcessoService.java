package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.exception.RecursoDuplicadoException;
import com.curso.jogo2026.exception.RecursoNaoEncontradoException;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaAcessoService {
    private final ContaAcessoRepository contaRepository;
    private final PessoaRepository pessoaRepository;
    private final PasswordEncoder passwordEncoder;

    public ContaAcessoService(
            ContaAcessoRepository contaRepository,
            PessoaRepository pessoaRepository,
            PasswordEncoder passwordEncoder) {
        this.contaRepository = contaRepository;
        this.pessoaRepository = pessoaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public ContaAcesso cadastrar(Long pessoaId, String login, String senha) {
        String loginNormalizado = normalizarLogin(login);
        validarSenha(senha);
        Pessoa pessoa = pessoaRepository.findById(pessoaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pessoa não encontrada"));
        if (pessoa.getStatus() != com.curso.jogo2026.domain.Status.ATIVO) {
            throw new IllegalArgumentException("Pessoa deve estar ativa para criar uma conta");
        }
        if (contaRepository.existsByPessoaId(pessoaId)) {
            throw new RecursoDuplicadoException("Pessoa já possui uma conta de acesso");
        }
        if (contaRepository.existsByLoginIgnoreCase(loginNormalizado)) {
            throw new RecursoDuplicadoException("Login já cadastrado");
        }
        return contaRepository.save(new ContaAcesso(
                pessoa,
                loginNormalizado,
                passwordEncoder.encode(senha)));
    }

    @Transactional(readOnly = true)
    public ContaAcesso buscarPorLogin(String login) {
        return contaRepository.findByLoginIgnoreCase(normalizarLogin(login))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta de acesso não encontrada"));
    }

    @Transactional
    public void alterarSenha(String login, String senhaAtual, String novaSenha) {
        ContaAcesso conta = contaRepository.findByLoginIgnoreCase(normalizarLogin(login))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta de acesso não encontrada"));
        validarSenha(novaSenha);
        if (!passwordEncoder.matches(senhaAtual, conta.getSenhaHash())) {
            throw new IllegalArgumentException("Senha atual inválida");
        }
        if (passwordEncoder.matches(novaSenha, conta.getSenhaHash())) {
            throw new IllegalArgumentException("Nova senha deve ser diferente da atual");
        }
        conta.alterarSenha(passwordEncoder.encode(novaSenha));
    }

    private static String normalizarLogin(String login) {
        if (login == null || login.isBlank()) throw new IllegalArgumentException("Login é obrigatório");
        return login.trim().toLowerCase(Locale.ROOT);
    }

    private static void validarSenha(String senha) {
        if (senha == null || senha.length() < 12) {
            throw new IllegalArgumentException("Senha deve possuir ao menos 12 caracteres");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Senha não pode ultrapassar 72 bytes em UTF-8");
        }
    }
}
