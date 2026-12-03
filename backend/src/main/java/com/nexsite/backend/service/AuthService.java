package com.nexsite.backend.service;

import com.nexsite.backend.dto.LoginDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.CredenciaisInvalidasException;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthService {

    public static final String CONTA_SUSPENSA = "Esta conta foi suspensa pela administração do NexSite.";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService tentativas;

    // Hash de uma senha que ninguém conhece. Serve para gastar o mesmo tempo de BCrypt
    // quando o e-mail não existe (senão a resposta mais rápida entregaria quais e-mails têm conta).
    private final String hashFalso;

    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       LoginAttemptService tentativas) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.tentativas = tentativas;
        this.hashFalso = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public Usuario autenticar(LoginDTO dto, String ip) {
        String email = dto.getEmail().trim().toLowerCase();

        // 1. Bloqueado por excesso de erros? Nem confere a senha.
        tentativas.verificarBloqueio(ip, email);

        // 2. Confere e-mail e senha (sempre faz a comparação BCrypt, mesmo se o e-mail não existir)
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        String hash = usuario != null ? usuario.getSenha() : hashFalso;
        boolean senhaConfere = passwordEncoder.matches(dto.getSenha(), hash);

        if (usuario == null || !senhaConfere) {
            tentativas.registrarFalha(ip, email);
            throw new CredenciaisInvalidasException();
        }

        tentativas.registrarSucesso(ip, email);
        // Só depois da senha certa: quem não sabe a senha não descobre que a conta foi suspensa
        if (usuario.isSuspensa()) {
            throw new AcessoNegadoException(CONTA_SUSPENSA);
        }
        return usuario;
    }

    /**
     * Chamar depois de um login certo. Conta inativa volta a ficar ativa (a empresa reaparece no site).
     * Devolve true se reativou, para o site avisar "Sua conta foi reativada".
     */
    public boolean reativarSeInativa(Usuario usuario) {
        if (usuario.isAtivo()) return false;
        usuario.setAtivo(true);
        usuarioRepository.save(usuario);
        return true;
    }
}
