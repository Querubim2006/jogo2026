package com.curso.jogo2026.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.domain.Status;
import com.curso.jogo2026.domain.StatusContaAcesso;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import com.curso.jogo2026.repository.PessoaRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdministradorInicialServiceTest {
    @Mock ContaAcessoRepository contaRepository;
    @Mock PessoaRepository pessoaRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks AdministradorInicialService service;

    @Test
    void criaAdministradorComOperadorEHashEIgnoraExecucaoSeguinte() {
        AdministradorInicialProperties properties = new AdministradorInicialProperties(
                true, "Admin GamePort", "admin@example.com", "52998224725",
                "administrador", "SenhaInicial-Segura-14");
        when(contaRepository.contarContasAtivasComPerfil(
                PerfilAcesso.ADMINISTRADOR, StatusContaAcesso.ATIVA, Status.ATIVO))
                .thenReturn(0L, 1L);
        when(pessoaRepository.existsByCpf("52998224725")).thenReturn(false);
        when(pessoaRepository.existsByEmailIgnoreCase("admin@example.com")).thenReturn(false);
        when(contaRepository.existsByLoginIgnoreCase("administrador")).thenReturn(false);
        when(passwordEncoder.encode("SenhaInicial-Segura-14")).thenReturn("{bcrypt}hash");
        when(pessoaRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(contaRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<ContaAcesso> criada = service.criarSeNecessario(properties);
        Optional<ContaAcesso> segundaExecucao = service.criarSeNecessario(properties);

        assertTrue(criada.isPresent());
        assertEquals("{bcrypt}hash", criada.orElseThrow().getSenhaHash());
        assertTrue(criada.orElseThrow().possuiPerfil(PerfilAcesso.OPERADOR));
        assertTrue(criada.orElseThrow().possuiPerfil(PerfilAcesso.ADMINISTRADOR));
        assertFalse(segundaExecucao.isPresent());
        verify(contaRepository).save(any(ContaAcesso.class));
    }
}
