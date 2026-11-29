package com.curso.jogo2026.service;

import com.curso.jogo2026.domain.ContaAcesso;
import com.curso.jogo2026.domain.PerfilAcesso;
import com.curso.jogo2026.repository.ContaAcessoRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaAcessoUserDetailsService implements UserDetailsService {
    private final ContaAcessoRepository repository;

    public ContaAcessoUserDetailsService(ContaAcessoRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        ContaAcesso conta = repository.findByLoginIgnoreCase(login.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("Login ou senha inválidos"));
        String[] authorities = conta.getPerfis().stream()
                .map(PerfilAcesso::name)
                .map(perfil -> "ROLE_" + perfil)
                .toArray(String[]::new);
        return User.withUsername(conta.getLogin())
                .password(conta.getSenhaHash())
                .authorities(authorities)
                .disabled(!conta.podeAutenticar())
                .build();
    }
}
