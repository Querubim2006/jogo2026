package com.curso.jogo2026.security;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.DocumentoFiscal;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import com.curso.jogo2026.service.ContaAcessoService;
import com.curso.jogo2026.service.PessoaService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContaAcessoSecurityTest {
    private static final String SENHA = "senha-segura-12";
    private static final String NOVA_SENHA = "nova-senha-segura-12";

    @Autowired MockMvc mockMvc;
    @Autowired PessoaService pessoaService;
    @Autowired ContaAcessoService contaAcessoService;
    @Autowired ContaAcessoRepository contaAcessoRepository;
    @Autowired PessoaRepository pessoaRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void deixaInfraestruturaPublicaEProtegeJogos() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/jogos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permiteCadastrarPessoaSemCredencialParaBootstrap() throws Exception {
        long marker = System.nanoTime();
        String cpf = cpfUnico(marker);
        mockMvc.perform(post("/api/pessoas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Pessoa inicial","email":"bootstrap-%d@example.com","cpf":"%s"}
                                """.formatted(marker, cpf)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cpf").value(cpf));
    }

    @Test
    void criaContaPublicamenteComHashEPermiteConsultaComBasic() throws Exception {
        Pessoa pessoa = criarPessoa();
        String login = "operador." + System.nanoTime();

        mockMvc.perform(post("/api/contas-acesso")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pessoaId":%d,"login":"%s","senha":"%s"}
                                """.formatted(pessoa.getId(), login, SENHA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.login").value(login))
                .andExpect(jsonPath("$.perfis[0]").value("OPERADOR"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        ContaAcesso conta = contaAcessoRepository.findByLoginIgnoreCase(login).orElseThrow();
        assertTrue(conta.getSenhaHash().startsWith("{bcrypt}"));
        assertTrue(passwordEncoder.matches(SENHA, conta.getSenhaHash()));

        mockMvc.perform(get("/api/contas-acesso/me").with(httpBasic(login, SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(login))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void rejeitaSenhaIncorretaEContaBloqueada() throws Exception {
        ContaAcesso conta = criarConta();

        mockMvc.perform(get("/api/contas-acesso/me")
                        .with(httpBasic(conta.getLogin(), "senha-que-nao-e-correta")))
                .andExpect(status().isUnauthorized());

        conta.bloquear();
        contaAcessoRepository.saveAndFlush(conta);
        mockMvc.perform(get("/api/contas-acesso/me")
                        .with(httpBasic(conta.getLogin(), SENHA)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permiteAlterarSenhaERejeitaCredencialAntiga() throws Exception {
        ContaAcesso conta = criarConta();

        mockMvc.perform(put("/api/contas-acesso/me/senha")
                        .with(httpBasic(conta.getLogin(), SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAtual":"%s","novaSenha":"%s"}
                                """.formatted(SENHA, NOVA_SENHA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/contas-acesso/me")
                        .with(httpBasic(conta.getLogin(), SENHA)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/contas-acesso/me")
                        .with(httpBasic(conta.getLogin(), NOVA_SENHA)))
                .andExpect(status().isOk());
    }

    private ContaAcesso criarConta() {
        Pessoa pessoa = criarPessoa();
        return contaAcessoService.cadastrar(
                pessoa.getId(), "operador." + System.nanoTime(), SENHA);
    }

    private Pessoa criarPessoa() {
        long marker = System.nanoTime();
        return pessoaService.cadastrar(new Pessoa(
                "Pessoa de teste",
                "pessoa-seguranca-" + marker + "@example.com",
                cpfUnico(marker),
                LocalDate.now()));
    }

    private String cpfUnico(long seed) {
        long numero = Math.floorMod(seed, 1_000_000_000L);
        while (true) {
            String base = String.format("%09d", numero);
            String primeiro = base + calcularDigito(base, 10);
            String cpf = primeiro + calcularDigito(primeiro, 11);
            if (DocumentoFiscal.cpfValido(cpf) && !pessoaRepository.existsByCpf(cpf)) {
                return cpf;
            }
            numero = (numero + 1) % 1_000_000_000L;
        }
    }

    private int calcularDigito(String base, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += Character.getNumericValue(base.charAt(i)) * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
