package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.DocumentoFiscal;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.exception.RecursoDuplicadoException;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdministradorInicialService {
    private final ContaAcessoRepository contaRepository;
    private final PessoaRepository pessoaRepository;
    private final PasswordEncoder passwordEncoder;

    public AdministradorInicialService(
            ContaAcessoRepository contaRepository,
            PessoaRepository pessoaRepository,
            PasswordEncoder passwordEncoder) {
        this.contaRepository = contaRepository;
        this.pessoaRepository = pessoaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Optional<ContaAcesso> criarSeNecessario(AdministradorInicialProperties properties) {
        if (contaRepository.contarContasAtivasComPerfil(
                PerfilAcesso.ADMINISTRADOR,
                com.curso.jogo2026.domain.StatusContaAcesso.ATIVA,
                com.curso.jogo2026.domain.Status.ATIVO) > 0) {
            return Optional.empty();
        }

        validarPropriedades(properties);
        String login = properties.login().trim().toLowerCase(Locale.ROOT);
        String email = properties.email().trim().toLowerCase(Locale.ROOT);
        String cpf = properties.cpf().replaceAll("\\D", "");
        if (!DocumentoFiscal.cpfValido(cpf)) {
            throw new IllegalArgumentException("INITIAL_ADMIN_CPF inválido");
        }
        if (pessoaRepository.existsByCpf(cpf)) {
            throw new RecursoDuplicadoException("CPF do administrador inicial já cadastrado");
        }
        if (pessoaRepository.existsByEmailIgnoreCase(email)) {
            throw new RecursoDuplicadoException("E-mail do administrador inicial já cadastrado");
        }
        if (contaRepository.existsByLoginIgnoreCase(login)) {
            throw new RecursoDuplicadoException("Login do administrador inicial já cadastrado");
        }

        Pessoa pessoa = pessoaRepository.save(new Pessoa(
                properties.nome(), email, cpf, LocalDate.now()));
        ContaAcesso conta = new ContaAcesso(
                pessoa, login, passwordEncoder.encode(properties.senha()));
        conta.substituirPerfis(EnumSet.of(PerfilAcesso.OPERADOR, PerfilAcesso.ADMINISTRADOR));
        return Optional.of(contaRepository.save(conta));
    }

    private static void validarPropriedades(AdministradorInicialProperties properties) {
        if (properties == null) throw new IllegalArgumentException("Configuração do administrador inicial ausente");
        exigir(properties.nome(), "INITIAL_ADMIN_NAME");
        exigir(properties.email(), "INITIAL_ADMIN_EMAIL");
        exigir(properties.cpf(), "INITIAL_ADMIN_CPF");
        exigir(properties.login(), "INITIAL_ADMIN_LOGIN");
        String senha = properties.senha();
        exigir(senha, "INITIAL_ADMIN_PASSWORD");
        if (senha.length() < 12 || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("INITIAL_ADMIN_PASSWORD deve possuir de 12 a 72 bytes em UTF-8");
        }
        if (!properties.login().trim().matches("^[A-Za-z0-9._-]{3,80}$")) {
            throw new IllegalArgumentException("INITIAL_ADMIN_LOGIN deve ter de 3 a 80 caracteres alfanuméricos, ponto, hífen ou sublinhado");
        }
    }

    private static void exigir(String valor, String propriedade) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(propriedade + " é obrigatório quando o bootstrap está ativo");
        }
    }
}
