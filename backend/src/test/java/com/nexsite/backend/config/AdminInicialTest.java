package com.nexsite.backend.config;

import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitário: a conta de administrador nasce do .env (ADMIN_EMAIL / ADMIN_SENHA). */
@DisplayName("Unitário: AdminInicial")
@ExtendWith(MockitoExtension.class)
class AdminInicialTest {

    @Mock
    private UsuarioRepository usuarios;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private AdminInicial com(String email, String senha) {
        return new AdminInicial(usuarios, encoder, email, senha);
    }

    @Test
    @DisplayName("cria o admin com o e-mail padronizado e a senha em BCrypt")
    void cria() {
        when(usuarios.findByEmail("admin@nexsite.com")).thenReturn(Optional.empty());

        assertThat(com("  Admin@NexSite.com ", "senha-do-admin").criarSeFaltar()).isTrue();

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(salvo.capture());
        assertThat(salvo.getValue().getEmail()).isEqualTo("admin@nexsite.com");
        assertThat(salvo.getValue().getTipoPerfil()).isEqualTo(TipoPerfil.ADMIN);
        assertThat(salvo.getValue().getSenha()).isNotEqualTo("senha-do-admin");
        assertThat(encoder.matches("senha-do-admin", salvo.getValue().getSenha())).isTrue();
    }

    @Test
    @DisplayName("sem as variáveis, com senha curta ou com o e-mail já usado: não cria nem altera nada")
    void naoCria() {
        assertThat(com("", "").criarSeFaltar()).isFalse();
        assertThat(com("admin@nexsite.com", "").criarSeFaltar()).isFalse();
        assertThat(com("admin@nexsite.com", "curta").criarSeFaltar()).isFalse();

        Usuario existente = new Usuario("Maria Souza", "admin@nexsite.com", "hash", TipoPerfil.USUARIO);
        when(usuarios.findByEmail("admin@nexsite.com")).thenReturn(Optional.of(existente));
        assertThat(com("admin@nexsite.com", "senha-do-admin").criarSeFaltar()).isFalse();
        assertThat(existente.getTipoPerfil()).isEqualTo(TipoPerfil.USUARIO);

        verify(usuarios, never()).save(any());
    }
}
