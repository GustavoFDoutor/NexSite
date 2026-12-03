package com.nexsite.backend.config;

import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria a conta de administrador quando o back-end inicia, a partir do .env (ou de variáveis de ambiente):
 *   ADMIN_EMAIL=admin@seudominio.com
 *   ADMIN_SENHA=uma-senha-forte
 * A senha nunca fica em arquivo versionado. Se as duas não estiverem definidas, nenhum admin é criado.
 * Se o e-mail já tem conta, nada muda (a senha do .env não sobrescreve a do banco: troque pela página da conta).
 */
@Component
public class AdminInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicial.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String senha;

    public AdminInicial(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                        @Value("${nexsite.admin.email:}") String email,
                        @Value("${nexsite.admin.senha:}") String senha) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.senha = senha == null ? "" : senha;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        criarSeFaltar();
    }

    /** Devolve true se criou a conta agora. */
    @Transactional
    public boolean criarSeFaltar() {
        if (email.isEmpty() || senha.isEmpty()) return false;
        if (senha.length() < 8 || senha.length() > 72) {
            log.warn("ADMIN_SENHA precisa ter entre 8 e 72 caracteres. A conta de administrador não foi criada.");
            return false;
        }
        var existente = usuarioRepository.findByEmail(email);
        if (existente.isPresent()) {
            if (existente.get().getTipoPerfil() != TipoPerfil.ADMIN) {
                log.warn("ADMIN_EMAIL ({}) já pertence a uma conta que não é de administrador. Nada foi alterado.", email);
            }
            return false;
        }
        usuarioRepository.save(new Usuario("Administrador", email, passwordEncoder.encode(senha), TipoPerfil.ADMIN));
        log.info("Conta de administrador criada para {}.", email);
        return true;
    }
}
