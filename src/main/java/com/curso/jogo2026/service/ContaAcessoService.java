package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Status;
import com.curso.jogo2026.domain.StatusContaAcesso;
import com.curso.jogo2026.exception.RecursoDuplicadoException;
import com.curso.jogo2026.exception.RecursoNaoEncontradoException;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

@Service
public class ContaAcessoService {
    private final ContaAcessoRepository contaRepository;
    private final PessoaRepository pessoaRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaSegurancaService auditoria;

    public ContaAcessoService(
            ContaAcessoRepository contaRepository,
            PessoaRepository pessoaRepository,
            PasswordEncoder passwordEncoder,
            AuditoriaSegurancaService auditoria) {
        this.contaRepository = contaRepository;
        this.pessoaRepository = pessoaRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso cadastrar(Long pessoaId, String login, String senha) {
        return cadastrar(pessoaId, login, senha, null, null);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso cadastrar(Long pessoaId, String login, String senha,
            String loginAdministrador, String enderecoOrigem) {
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
        ContaAcesso criada = contaRepository.save(new ContaAcesso(
                pessoa,
                loginNormalizado,
                passwordEncoder.encode(senha)));
        auditoria.registrar(TipoEventoSeguranca.CONTA_CRIADA,
                buscarAtorId(loginAdministrador), criada.getId(), null, enderecoOrigem);
        return criada;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso alterarPerfis(Long id, Set<PerfilAcesso> perfis) {
        return alterarPerfis(id, perfis, null, null);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso alterarPerfis(Long id, Set<PerfilAcesso> perfis,
            String loginAdministrador, String enderecoOrigem) {
        ContaAcesso conta = buscarPorId(id);
        if (perfis == null || perfis.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um perfil");
        }
        boolean perdeAdministrador = conta.getStatus() == StatusContaAcesso.ATIVA
                && conta.getPessoa().getStatus() == Status.ATIVO
                && conta.possuiPerfil(PerfilAcesso.ADMINISTRADOR)
                && !perfis.contains(PerfilAcesso.ADMINISTRADOR);
        if (perdeAdministrador && quantidadeAdministradoresAtivos() <= 1) {
            throw new IllegalArgumentException(
                    "O sistema deve manter ao menos um administrador ativo");
        }
        conta.substituirPerfis(perfis);
        auditoria.registrar(TipoEventoSeguranca.PERFIS_ALTERADOS,
                buscarAtorId(loginAdministrador), conta.getId(), null, enderecoOrigem);
        return conta;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso alterarStatus(Long id, StatusContaAcesso novoStatus, String loginAdministrador) {
        return alterarStatus(id, novoStatus, loginAdministrador, null);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ContaAcesso alterarStatus(Long id, StatusContaAcesso novoStatus,
            String loginAdministrador, String enderecoOrigem) {
        if (novoStatus == null) throw new IllegalArgumentException("Status é obrigatório");
        ContaAcesso conta = buscarPorId(id);
        if (novoStatus == StatusContaAcesso.BLOQUEADA) {
            if (conta.getLogin().equalsIgnoreCase(normalizarLogin(loginAdministrador))) {
                throw new IllegalArgumentException("Não é permitido bloquear a própria conta");
            }
            boolean removeAdministradorAtivo = conta.getStatus() == StatusContaAcesso.ATIVA
                    && conta.getPessoa().getStatus() == Status.ATIVO
                    && conta.possuiPerfil(PerfilAcesso.ADMINISTRADOR);
            if (removeAdministradorAtivo && quantidadeAdministradoresAtivos() <= 1) {
                throw new IllegalArgumentException(
                        "O sistema deve manter ao menos um administrador ativo");
            }
            conta.bloquear();
        } else {
            conta.ativar();
        }
        auditoria.registrar(TipoEventoSeguranca.STATUS_ALTERADO,
                buscarAtorId(loginAdministrador), conta.getId(), null, enderecoOrigem);
        return conta;
    }

    @Transactional(readOnly = true)
    public long quantidadeAdministradoresAtivos() {
        return contaRepository.contarContasAtivasComPerfil(
                PerfilAcesso.ADMINISTRADOR, StatusContaAcesso.ATIVA, Status.ATIVO);
    }

    @Transactional(readOnly = true)
    public ContaAcesso buscarPorId(Long id) {
        return contaRepository.findDetalhadaById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta de acesso não encontrada"));
    }

    @Transactional(readOnly = true)
    public ContaAcesso buscarPorLogin(String login) {
        return contaRepository.findByLoginIgnoreCase(normalizarLogin(login))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta de acesso não encontrada"));
    }

    @Transactional
    public void alterarSenha(String login, String senhaAtual, String novaSenha) {
        alterarSenha(login, senhaAtual, novaSenha, null);
    }

    @Transactional
    public void alterarSenha(String login, String senhaAtual, String novaSenha,
            String enderecoOrigem) {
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
        auditoria.registrar(TipoEventoSeguranca.SENHA_ALTERADA,
                conta.getId(), conta.getId(), null, enderecoOrigem);
    }

    private Long buscarAtorId(String login) {
        if (login == null || login.isBlank()) return null;
        return contaRepository.findByLoginIgnoreCase(normalizarLogin(login))
                .map(ContaAcesso::getId).orElse(null);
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
