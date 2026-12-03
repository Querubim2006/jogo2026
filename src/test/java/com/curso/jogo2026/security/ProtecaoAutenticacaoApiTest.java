package com.curso.jogo2026.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.DocumentoFiscal;
import com.curso.jogo2026.domain.EventoSeguranca;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.domain.ProtecaoAutenticacao;
import com.curso.jogo2026.domain.StatusContaAcesso;
import com.curso.jogo2026.domain.TipoEventoSeguranca;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.EventoSegurancaRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import com.curso.jogo2026.repository.ProtecaoAutenticacaoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProtecaoAutenticacaoApiTest {
    private static final String SENHA = "OperadorTeste2026!";
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired MockMvc mockMvc;
    @Autowired ContaAcessoRepository contaRepository;
    @Autowired PessoaRepository pessoaRepository;
    @Autowired ProtecaoAutenticacaoRepository protecaoRepository;
    @Autowired EventoSegurancaRepository eventoRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void quintaFalhaBloqueiaMesmoQuandoSenhaSeguinteEstaCorreta() throws Exception {
        ContaAcesso conta = criarConta("Operador Limite", PerfilAcesso.OPERADOR);
        String login = conta.getLogin();
        String respostaEsperada = null;

        for (int i = 0; i < 5; i++) {
            MvcResult resultado = mockMvc.perform(post("/api/autenticacao/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(jsonLogin(login, "senha-incorreta")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Login ou senha inválidos"))
                    .andReturn();
            respostaEsperada = resultado.getResponse().getContentAsString();
            assertFalse(respostaEsperada.contains(login));
            assertFalse(respostaEsperada.contains("senha-incorreta"));
        }

        String tentativaCorretaDuranteBloqueio = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(login, SENHA)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Login ou senha inválidos"))
                .andReturn().getResponse().getContentAsString();
        assertEquals("Login ou senha inválidos", jsonMapper.readTree(respostaEsperada)
                .get("message").asText());
        assertEquals("Login ou senha inválidos", jsonMapper.readTree(tentativaCorretaDuranteBloqueio)
                .get("message").asText());

        String chave = hashLogin(login);
        ProtecaoAutenticacao protecao = protecaoRepository.findByChaveLogin(chave).orElseThrow();
        assertEquals(5, protecao.getFalhasConsecutivas());
        assertEquals(5, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.LOGIN_FALHA, chave));
        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.BLOQUEIO_TEMPORARIO_ATIVADO, chave));
        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.LOGIN_RECUSADO_BLOQUEIO, chave));
        assertEquals(5, eventoRepository.findAll().stream()
                .filter(e -> chave.equals(e.getIdentificadorHash())
                        && e.getTipo() == TipoEventoSeguranca.LOGIN_FALHA)
                .map(EventoSeguranca::getAlvoContaId).filter(conta.getId()::equals).count());
    }

    @Test
    void loginInexistenteEsenhaErradaTemRespostaGenericaIgual() throws Exception {
        ContaAcesso conta = criarConta("Operador Enumeração", PerfilAcesso.OPERADOR);
        String conhecida = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(conta.getLogin(), "incorreta")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String inexistente = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin("nao.existe." + System.nanoTime(), "incorreta")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertEquals("Login ou senha inválidos", jsonMapper.readTree(conhecida).get("message").asText());
        assertEquals(jsonMapper.readTree(conhecida).get("message").asText(),
                jsonMapper.readTree(inexistente).get("message").asText());
        assertFalse(inexistente.contains("nao.existe."));
    }

    @Test
    void apenasAdministradorConsultaAuditoriaPaginadaSemHash() throws Exception {
        ContaAcesso admin = criarConta("Administrador Auditoria", PerfilAcesso.ADMINISTRADOR);
        ContaAcesso operador = criarConta("Operador Auditoria", PerfilAcesso.OPERADOR);
        String tokenAdmin = obterAccessToken(admin.getLogin(), SENHA);
        String tokenOperador = obterAccessToken(operador.getLogin(), SENHA);

        mockMvc.perform(get("/api/auditoria-seguranca")
                        .header("Authorization", "Bearer " + tokenOperador))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/auditoria-seguranca")
                        .param("tipo", "LOGIN_SUCESSO")
                        .param("page", "0")
                        .param("size", "20")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].tipo").value("LOGIN_SUCESSO"))
                .andExpect(jsonPath("$.conteudo[0].identificadorHash").doesNotExist())
                .andExpect(jsonPath("$.conteudo[0].senha").doesNotExist())
                .andExpect(jsonPath("$.conteudo[0].accessToken").doesNotExist());
    }

    @Test
    void auditaCriacaoAlteracoesRefreshELogoutNaConta() throws Exception {
        ContaAcesso admin = criarConta("Administrador Ações", PerfilAcesso.ADMINISTRADOR);
        String tokenAdmin = obterAccessToken(admin.getLogin(), SENHA);
        Pessoa pessoa = novaPessoa("Operador Auditado");

        String contaJson = mockMvc.perform(post("/api/contas-acesso")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pessoaId\":" + pessoa.getId()
                                + ",\"login\":\"operador.audit." + System.nanoTime()
                                + "\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode contaCriada = jsonMapper.readTree(contaJson);
        Long contaId = contaCriada.get("id").asLong();
        String login = contaCriada.get("login").asText();

        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.CONTA_CRIADA, null));

        mockMvc.perform(put("/api/contas-acesso/{id}/perfis", contaId)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfis\":[\"OPERADOR\"]}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/contas-acesso/{id}/status", contaId)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BLOQUEADA\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/contas-acesso/{id}/status", contaId)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ATIVA\"}"))
                .andExpect(status().isOk());

        String operatorTokensJson = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(login, SENHA)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode operatorTokens = jsonMapper.readTree(operatorTokensJson);

        mockMvc.perform(put("/api/contas-acesso/me/senha")
                        .header("Authorization", "Bearer " + operatorTokens.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"" + SENHA
                                + "\",\"novaSenha\":\"SenhaNovaAula172026!\"}"))
                .andExpect(status().isNoContent());

        JsonNode refresh = jsonMapper.readTree(mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\""
                                + operatorTokens.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/autenticacao/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/autenticacao/logout-todos")
                        .header("Authorization", "Bearer " + operatorTokens.get("accessToken").asText()))
                .andExpect(status().isNoContent());

        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.SENHA_ALTERADA, null));
        assertEquals(1, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.PERFIS_ALTERADOS, null));
        assertEquals(2, eventoRepository.countByTipoAndIdentificadorHash(
                TipoEventoSeguranca.STATUS_ALTERADO, null));
        assertEquals(1, eventoRepository.findAll().stream()
                .filter(e -> e.getTipo() == TipoEventoSeguranca.CONTA_CRIADA
                        && contaId.equals(e.getAlvoContaId())
                        && admin.getId().equals(e.getAtorContaId())).count());
        assertEquals(1, eventoRepository.findAll().stream()
                .filter(e -> e.getTipo() == TipoEventoSeguranca.REFRESH_SUCESSO
                        && contaId.equals(e.getAtorContaId())).count());
        assertEquals(1, eventoRepository.findAll().stream()
                .filter(e -> e.getTipo() == TipoEventoSeguranca.LOGOUT
                        && contaId.equals(e.getAlvoContaId())).count());
        assertEquals(1, eventoRepository.findAll().stream()
                .filter(e -> e.getTipo() == TipoEventoSeguranca.LOGOUT_GLOBAL
                        && contaId.equals(e.getAlvoContaId())).count());
    }

    private String obterAccessToken(String login, String senha) throws Exception {
        String response = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin(login, senha)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(response).get("accessToken").asText();
    }

    private String jsonLogin(String login, String senha) {
        return "{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}";
    }

    private ContaAcesso criarConta(String nome, PerfilAcesso perfil) {
        Pessoa pessoa = novaPessoa(nome);
        ContaAcesso conta = new ContaAcesso(pessoa,
                nome.toLowerCase().replace(' ', '.') + "." + System.nanoTime(),
                passwordEncoder.encode(SENHA));
        if (perfil == PerfilAcesso.ADMINISTRADOR) {
            conta.substituirPerfis(Set.of(PerfilAcesso.OPERADOR, PerfilAcesso.ADMINISTRADOR));
        }
        return contaRepository.saveAndFlush(conta);
    }

    private Pessoa novaPessoa(String nome) {
        long seed = System.nanoTime();
        String cpf = cpfUnico(seed);
        return pessoaRepository.saveAndFlush(new Pessoa(nome,
                "aula17." + seed + "@example.com", cpf, LocalDate.now()));
    }

    private String cpfUnico(long seed) {
        long numero = Math.floorMod(seed, 1_000_000_000L);
        while (true) {
            String base = String.format("%09d", numero);
            String primeiro = base + digito(base, 10);
            String cpf = primeiro + digito(primeiro, 11);
            if (DocumentoFiscal.cpfValido(cpf) && !pessoaRepository.existsByCpf(cpf)) return cpf;
            numero = (numero + 1) % 1_000_000_000L;
        }
    }

    private int digito(String base, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += Character.getNumericValue(base.charAt(i)) * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private String hashLogin(String login) throws NoSuchAlgorithmException {
        byte[] bytes = MessageDigest.getInstance("SHA-256")
                .digest(login.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(bytes);
    }
}
