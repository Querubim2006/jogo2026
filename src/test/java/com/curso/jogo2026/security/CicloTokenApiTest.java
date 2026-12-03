package com.curso.jogo2026.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.DocumentoFiscal;
import com.curso.jogo2026.domain.MotivoRevogacaoRefreshToken;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.domain.SessaoRefreshToken;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import com.curso.jogo2026.repository.SessaoRefreshTokenRepository;
import com.curso.jogo2026.service.PessoaService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.LocalDate;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CicloTokenApiTest {
    private static final String SENHA = "senha-teste-aula16";

    @Autowired MockMvc mockMvc;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    @Autowired PessoaService pessoaService;
    @Autowired PessoaRepository pessoaRepository;
    @Autowired ContaAcessoRepository contaRepository;
    @Autowired SessaoRefreshTokenRepository sessaoRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void rotacionaEReutilizacaoRevogaTodaAFamiliaMesmoRetornando401() throws Exception {
        ContaAcesso conta = criarConta();
        JsonNode primeiro = login(conta.getLogin());
        JsonNode segundo = renovar(primeiro.get("refreshToken").asText());
        assertNotEquals(primeiro.get("refreshToken").asText(),
                segundo.get("refreshToken").asText());

        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + primeiro.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Refresh token inválido ou expirado"));

        List<SessaoRefreshToken> familia = sessaoRepository.findAllByFamiliaId(
                familiaDo(primeiro.get("refreshToken").asText()));
        assertEquals(2, familia.size());
        assertEquals(2, familia.stream().filter(s -> s.getRevogadaEm() != null
                && s.getMotivoRevogacao() == MotivoRevogacaoRefreshToken.REUTILIZACAO).count());

        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + segundo.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutLocalImpedeNovaRenovacao() throws Exception {
        JsonNode tokens = login(criarConta().getLogin());
        String refresh = tokens.get("refreshToken").asText();
        mockMvc.perform(post("/api/autenticacao/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void contaInativadaNaoRenovaERegistraMotivo() throws Exception {
        ContaAcesso conta = criarConta();
        JsonNode tokens = login(conta.getLogin());
        conta.getPessoa().inativar();
        pessoaRepository.saveAndFlush(conta.getPessoa());

        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + tokens.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized());
        SessaoRefreshToken sessao = sessaoRepository.findByTokenHash(
                calcularHash(tokens.get("refreshToken").asText())).orElseThrow();
        assertEquals(MotivoRevogacaoRefreshToken.CONTA_INATIVA, sessao.getMotivoRevogacao());
    }

    @Test
    void logoutGlobalRevogaAsFamiliasDaConta() throws Exception {
        ContaAcesso conta = criarConta();
        JsonNode primeiro = login(conta.getLogin());
        JsonNode segundo = login(conta.getLogin());

        mockMvc.perform(post("/api/autenticacao/logout-todos")
                        .header("Authorization", "Bearer " + primeiro.get("accessToken").asText()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + primeiro.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + segundo.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejeitaTokenDesconhecidoELogoutPermaneceIdempotente() throws Exception {
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"token-aleatorio-desconhecido\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/autenticacao/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"token-aleatorio-desconhecido\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejeitaExpiracaoAbsolutaEInatividadeComMotivosDiferentes() throws Exception {
        ContaAcesso conta = criarConta();
        Instant agora = Instant.now();
        String absoluto = "refresh-absoluto-expirado";
        sessaoRepository.saveAndFlush(new SessaoRefreshToken(conta, "familia-expirada",
                calcularHash(absoluto), agora.minus(Duration.ofHours(9)),
                agora.minus(Duration.ofMinutes(1)), agora.minusSeconds(1)));
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + absoluto + "\"}"))
                .andExpect(status().isUnauthorized());
        assertEquals(MotivoRevogacaoRefreshToken.EXPIRACAO_ABSOLUTA,
                sessaoRepository.findByTokenHash(calcularHash(absoluto)).orElseThrow()
                        .getMotivoRevogacao());

        String inativo = "refresh-inativo";
        sessaoRepository.saveAndFlush(new SessaoRefreshToken(conta, "familia-inativa",
                calcularHash(inativo), agora.minus(Duration.ofHours(1)),
                agora.minus(Duration.ofMinutes(31)), agora.plus(Duration.ofHours(1))));
        mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + inativo + "\"}"))
                .andExpect(status().isUnauthorized());
        assertEquals(MotivoRevogacaoRefreshToken.INATIVIDADE,
                sessaoRepository.findByTokenHash(calcularHash(inativo)).orElseThrow()
                        .getMotivoRevogacao());
    }

    private JsonNode renovar(String refresh) throws Exception {
        String response = mockMvc.perform(post("/api/autenticacao/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(response);
    }

    private JsonNode login(String login) throws Exception {
        String response = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + login + "\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshTokenExpiresAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(response);
    }

    private ContaAcesso criarConta() {
        long marker = System.nanoTime();
        long numero = Math.floorMod(marker, 1_000_000_000L);
        String cpf = cpfValido(numero);
        Pessoa pessoa = pessoaService.cadastrar(new Pessoa("Pessoa Aula 16",
                "aula16-" + marker + "@example.com", cpf, LocalDate.now()));
        return contaRepository.save(new ContaAcesso(pessoa, "aula16." + marker,
                passwordEncoder.encode(SENHA)));
    }

    private String cpfValido(long numero) {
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

    private String familiaDo(String refresh) throws Exception {
        String tokenHash = calcularHash(refresh);
        return sessaoRepository.findByTokenHash(tokenHash).orElseThrow().getFamiliaId();
    }

    private String calcularHash(String token) {
        try {
        byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
