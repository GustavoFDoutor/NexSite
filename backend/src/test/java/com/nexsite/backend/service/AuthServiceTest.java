package com.nexsite.backend.service;

import com.nexsite.backend.dto.LoginDTO;
import com.nexsite.backend.exception.CredenciaisInvalidasException;
import com.nexsite.backend.exception.MuitasTentativasException;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitário do login (repositório e limite de tentativas simulados). */
@DisplayName("Unitário: AuthService")
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String IP = "10.0.0.1";

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private LoginAttemptService tentativas;

    private PasswordEncoder encoder;
    private AuthService servico;
    private Usuario maria;

    @BeforeEach
    void preparar() {
        encoder = spy(new BCryptPasswordEncoder(4)); // custo baixo: o teste fica rápido
        servico = new AuthService(usuarios, encoder, tentativas);
        maria = new Usuario("Maria", "maria@exemplo.com", encoder.encode("senha-forte-123"), TipoPerfil.USUARIO);
    }

    private static LoginDTO login(String email, String senha) {
        LoginDTO dto = new LoginDTO();
        dto.setEmail(email);
        dto.setSenha(senha);
        return dto;
    }

    @Test
    @DisplayName("conta suspensa pelo admin: senha certa dá 403 e a conta não é reativada; senha errada continua 401")
    void contaSuspensa() {
        maria.setSuspensa(true);
        maria.setAtivo(false);
        when(usuarios.findByEmail("maria@exemplo.com")).thenReturn(Optional.of(maria));

        assertThatThrownBy(() -> servico.autenticar(login("maria@exemplo.com", "senha-forte-123"), IP))
                .isInstanceOf(com.nexsite.backend.exception.AcessoNegadoException.class)
                .hasMessage(AuthService.CONTA_SUSPENSA);
        assertThatThrownBy(() -> servico.autenticar(login("maria@exemplo.com", "errada-123"), IP))
                .isInstanceOf(CredenciaisInvalidasException.class);
        assertThat(maria.isAtivo()).isFalse();
    }

    @Test
    @DisplayName("senha certa autentica e zera as tentativas (e-mail é padronizado em minúsculas)")
    void loginCerto() {
        when(usuarios.findByEmail("maria@exemplo.com")).thenReturn(Optional.of(maria));

        Usuario resultado = servico.autenticar(login("  Maria@Exemplo.COM ", "senha-forte-123"), IP);

        assertThat(resultado).isSameAs(maria);
        verify(tentativas).verificarBloqueio(IP, "maria@exemplo.com");
        verify(tentativas).registrarSucesso(IP, "maria@exemplo.com");
        verify(tentativas, never()).registrarFalha(any(), any());
    }

    @Test
    @DisplayName("senha errada: erro genérico e falha registrada")
    void senhaErrada() {
        when(usuarios.findByEmail("maria@exemplo.com")).thenReturn(Optional.of(maria));

        assertThatThrownBy(() -> servico.autenticar(login("maria@exemplo.com", "errada123"), IP))
                .isInstanceOf(CredenciaisInvalidasException.class)
                .hasMessage("E-mail ou senha incorretos.");
        verify(tentativas).registrarFalha(IP, "maria@exemplo.com");
    }

    @Test
    @DisplayName("e-mail inexistente: mesma mensagem e mesma comparação BCrypt (não revela quais e-mails existem)")
    void emailInexistente() {
        when(usuarios.findByEmail("ninguem@exemplo.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.autenticar(login("ninguem@exemplo.com", "qualquer123"), IP))
                .isInstanceOf(CredenciaisInvalidasException.class)
                .hasMessage("E-mail ou senha incorretos.");
        verify(encoder).matches(any(), any()); // a comparação aconteceu mesmo sem usuário
        verify(tentativas).registrarFalha(IP, "ninguem@exemplo.com");
    }

    @Test
    @DisplayName("bloqueado: nem confere a senha")
    void bloqueado() {
        doThrow(new MuitasTentativasException(60)).when(tentativas).verificarBloqueio(IP, "maria@exemplo.com");

        assertThatThrownBy(() -> servico.autenticar(login("maria@exemplo.com", "senha-forte-123"), IP))
                .isInstanceOf(MuitasTentativasException.class);
        verify(usuarios, never()).findByEmail(any());
    }

    @Test
    @DisplayName("conta inativa: entrar de novo reativa (e conta ativa não muda nada)")
    void reativaNoLogin() {
        maria.setAtivo(false);
        assertThat(servico.reativarSeInativa(maria)).isTrue();
        assertThat(maria.isAtivo()).isTrue();
        verify(usuarios).save(maria);

        assertThat(servico.reativarSeInativa(maria)).isFalse();
        verify(usuarios).save(maria); // continua uma vez só
    }
}
