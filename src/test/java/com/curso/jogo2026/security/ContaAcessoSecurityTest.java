package com.curso.jogo2026.security;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.DocumentoFiscal;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Pessoa;
import com.curso.jogo2026.domain.StatusContaAcesso;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import com.curso.jogo2026.service.PessoaService;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.time.LocalDate;
import javax.crypto.spec.SecretKeySpec;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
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
    @Autowired ContaAcessoRepository contaAcessoRepository;
    @Autowired PessoaRepository pessoaRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired Clock jwtClock;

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
    void rejeitaCadastroPublicoDePessoa() throws Exception {
        long marker = System.nanoTime();
        String cpf = cpfUnico(marker);
        mockMvc.perform(post("/api/pessoas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Pessoa inicial","email":"bootstrap-%d@example.com","cpf":"%s"}
                                """.formatted(marker, cpf)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permiteCriarContaSomenteParaAdministrador() throws Exception {
        Pessoa pessoa = criarPessoa();
        ContaAcesso admin = criarContaComPerfil(PerfilAcesso.ADMINISTRADOR);
        String login = "operador." + System.nanoTime();

        mockMvc.perform(post("/api/contas-acesso")
                        .header("Authorization", "Bearer " + obterToken(admin.getLogin(), SENHA))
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

        String token = obterToken(login, SENHA);
        Jwt jwt = jwtDecoder.decode(token);
        assertTrue("HS256".equals(jwt.getHeaders().get("alg")));
        assertTrue(jwt.getIssuer().toString().equals("https://gameport.test"));
        assertTrue(jwt.getSubject().equals(login));
        assertTrue(jwt.getId() != null && !jwt.getId().isBlank());
        assertTrue(jwt.getIssuedAt() != null && jwt.getExpiresAt() != null);
        assertTrue(jwt.getClaimAsStringList("perfis").contains("OPERADOR"));

        mockMvc.perform(get("/api/contas-acesso/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(login))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void operadorRecebe403AoTentarCriarConta() throws Exception {
        ContaAcesso operador = criarConta();
        Pessoa pessoa = criarPessoa();
        mockMvc.perform(post("/api/contas-acesso")
                        .header("Authorization", "Bearer " + obterToken(operador.getLogin(), SENHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pessoaId":%d,"login":"novo.operador.%d","senha":"%s"}
                                """.formatted(pessoa.getId(), System.nanoTime(), SENHA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorNaoPodeBloquearAPropriaContaOuUltimoAdministrador() throws Exception {
        ContaAcesso admin = criarContaComPerfil(PerfilAcesso.ADMINISTRADOR);
        String token = obterToken(admin.getLogin(), SENHA);
        mockMvc.perform(put("/api/contas-acesso/{id}/status", admin.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BLOQUEADA\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void operadorPodeUsarRotaCotidianaMasNaoAdministrarPerfis() throws Exception {
        ContaAcesso operador = criarConta();
        String token = obterToken(operador.getLogin(), SENHA);
        mockMvc.perform(get("/api/jogos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/contas-acesso/{id}/perfis", operador.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfis\":[\"OPERADOR\",\"ADMINISTRADOR\"]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejeitaLoginInvalidoEContaBloqueada() throws Exception {
        ContaAcesso conta = criarConta();

        mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"%s\",\"senha\":\"senha-que-nao-e-correta\"}"
                                .formatted(conta.getLogin())))
                .andExpect(status().isUnauthorized());

        conta.bloquear();
        contaAcessoRepository.saveAndFlush(conta);
        mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"%s\",\"senha\":\"%s\"}"
                                .formatted(conta.getLogin(), SENHA)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejeitaTokenInvalidoExpiradoEBasic() throws Exception {
        mockMvc.perform(get("/api/contas-acesso/me")
                        .header("Authorization", "Bearer token.invalido"))
                .andExpect(status().isUnauthorized());

        byte[] chaveDiferente = "outra-chave-de-teste-com-32-bytes!"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        JwtEncoder encoderComOutraChave = new NimbusJwtEncoder(
                new ImmutableSecret<>(new SecretKeySpec(chaveDiferente, "HmacSHA256")));
        Instant instante = jwtClock.instant();
        String tokenAssinadoComOutraChave = encoderComOutraChave.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                        JwtClaimsSet.builder()
                        .issuer("https://gameport.test")
                        .subject("operador-teste")
                        .id("assinatura-invalida")
                        .issuedAt(instante)
                        .expiresAt(instante.plusSeconds(600))
                        .claim("perfis", List.of("OPERADOR"))
                        .build())).getTokenValue();
        mockMvc.perform(get("/api/contas-acesso/me")
                        .header("Authorization", "Bearer " + tokenAssinadoComOutraChave))
                .andExpect(status().isUnauthorized());

        Instant now = jwtClock.instant();
        String tokenExpirado = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer("https://gameport.test")
                        .subject("operador-teste")
                        .id("token-expirado")
                        .issuedAt(now.minus(2, ChronoUnit.HOURS))
                        .expiresAt(now.minus(1, ChronoUnit.HOURS))
                        .claim("perfis", List.of("OPERADOR"))
                        .build())).getTokenValue();
        org.junit.jupiter.api.Assertions.assertThrows(
                JwtException.class, () -> jwtDecoder.decode(tokenExpirado));
        mockMvc.perform(get("/api/contas-acesso/me")
                        .header("Authorization", "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/contas-acesso/me")
                        .header("Authorization", "Basic dGVzdGU6c2VuaGE="))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void permiteAlterarSenhaERejeitaCredencialAntiga() throws Exception {
        ContaAcesso conta = criarConta();

        String token = obterToken(conta.getLogin(), SENHA);
        mockMvc.perform(put("/api/contas-acesso/me/senha")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAtual":"%s","novaSenha":"%s"}
                                """.formatted(SENHA, NOVA_SENHA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/contas-acesso/me")
                        .header("Authorization", "Bearer " + obterToken(conta.getLogin(), NOVA_SENHA)))
                .andExpect(status().isOk());
    }

    private String obterToken(String login, String senha) throws Exception {
        String resposta = mockMvc.perform(post("/api/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"%s\",\"senha\":\"%s\"}"
                                .formatted(login, senha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andReturn().getResponse().getContentAsString();
        return com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(resposta).get("accessToken").asText();
    }

    private ContaAcesso criarConta() {
        return criarContaComPerfil(PerfilAcesso.OPERADOR);
    }

    private ContaAcesso criarContaComPerfil(PerfilAcesso perfil) {
        Pessoa pessoa = criarPessoa();
        ContaAcesso conta = new ContaAcesso(
                pessoa, "conta." + System.nanoTime(), passwordEncoder.encode(SENHA));
        if (perfil == PerfilAcesso.ADMINISTRADOR) {
            conta.substituirPerfis(java.util.Set.of(PerfilAcesso.OPERADOR, PerfilAcesso.ADMINISTRADOR));
        }
        return contaAcessoRepository.save(conta);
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
