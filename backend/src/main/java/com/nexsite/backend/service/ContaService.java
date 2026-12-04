package com.nexsite.backend.service;

import com.nexsite.backend.dto.InativarContaDTO;
import com.nexsite.backend.dto.TrocaEmailDTO;
import com.nexsite.backend.dto.TrocaNomeDTO;
import com.nexsite.backend.dto.TrocaSenhaDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoAutenticadoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.UsuarioRepository;
import com.nexsite.backend.util.NomeUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dados de acesso da conta logada (pessoa ou empresa): trocar a senha e o e-mail de login.
 * As duas ações pedem a senha atual. Errar a senha atual conta no mesmo limite de tentativas do login.
 * A pessoa também troca o próprio nome (CR-20), sem senha, com as mesmas regras do cadastro.
 */
@Service
public class ContaService {

    static final String SENHA_ATUAL_INCORRETA = "A senha atual está incorreta.";
    static final String MSG_EMAIL_DO_ADMIN = "O e-mail do administrador não pode ser trocado.";
    static final String MSG_NOME_SO_PESSOA = "Só contas de pessoa trocam o nome aqui. O nome da empresa fica em \"Minha empresa\".";

    /**
     * CR-20: troca o nome da pessoa. Mesmas regras do cadastro (CadastroService): só letras, nome e sobrenome,
     * e a primeira letra de cada parte em maiúscula quando vier tudo minúsculo. Devolve o nome gravado.
     * Empresa e admin não usam esta rota: o nome da empresa é o do anúncio, e mudá-lo é outra regra.
     */
    @Transactional
    public String trocarNome(Usuario logado, TrocaNomeDTO pedido) {
        Usuario usuario = recarregar(logado);
        if (usuario.getTipoPerfil() != TipoPerfil.USUARIO) {
            throw new AcessoNegadoException(MSG_NOME_SO_PESSOA);
        }
        String nome = NomeUtil.limpar(pedido.getNome());
        if (!NomeUtil.temSoLetras(nome)) {
            throw new RegraNegocioException("O nome deve ter apenas letras.");
        }
        if (!NomeUtil.ehNomeCompleto(nome)) {
            throw new RegraNegocioException("Informe o nome completo (nome e sobrenome).");
        }
        nome = NomeUtil.capitalizar(nome);
        usuario.setNome(nome);
        usuarioRepository.save(usuario);
        return nome;
    }

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService tentativas;
    private final SessaoService sessaoService;

    public ContaService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                        LoginAttemptService tentativas, SessaoService sessaoService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.tentativas = tentativas;
        this.sessaoService = sessaoService;
    }

    /** Troca a senha e encerra as outras sessões da conta (a sessão de quem trocou continua). */
    @Transactional
    public void trocarSenha(Usuario logado, String tokenAtual, TrocaSenhaDTO pedido, String ip) {
        Usuario usuario = recarregar(logado);
        conferirSenhaAtual(usuario, pedido.getSenhaAtual(), ip);

        if (passwordEncoder.matches(pedido.getNovaSenha(), usuario.getSenha())) {
            throw new RegraNegocioException("A nova senha deve ser diferente da atual.");
        }
        usuario.setSenha(passwordEncoder.encode(pedido.getNovaSenha()));
        usuarioRepository.save(usuario);
        sessaoService.encerrarOutras(usuario, tokenAtual);
    }

    /** Troca o e-mail de login. Devolve o e-mail gravado (minúsculo e sem espaços, como no cadastro). */
    @Transactional
    public String trocarEmail(Usuario logado, TrocaEmailDTO pedido, String ip) {
        Usuario usuario = recarregar(logado);
        // O e-mail do admin vem do ADMIN_EMAIL (.env). Se mudasse aqui, o AdminInicial criaria
        // um segundo admin com o e-mail antigo na próxima vez que o servidor ligasse.
        // (A senha o admin pode trocar normalmente.)
        if (usuario.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new AcessoNegadoException(MSG_EMAIL_DO_ADMIN);
        }
        // A senha vem antes de tudo: sem ela, não dá nem para descobrir se um e-mail já tem conta
        conferirSenhaAtual(usuario, pedido.getSenhaAtual(), ip);

        String email = pedido.getNovoEmail().trim().toLowerCase();
        if (email.equals(usuario.getEmail())) {
            throw new RegraNegocioException("O novo e-mail é igual ao atual.");
        }
        if (usuarioRepository.existsByEmail(email)) {
            throw new RegraNegocioException("Este e-mail já está em uso.");
        }
        usuario.setEmail(email);
        // flush aqui: se outra conta pegou o e-mail ao mesmo tempo, a constraint UNIQUE barra agora
        // e o GlobalExceptionHandler responde "Este e-mail já está em uso."
        usuarioRepository.saveAndFlush(usuario);
        return email;
    }

    /**
     * Inativa a conta: nada é apagado e todas as sessões são encerradas.
     * Empresa de conta inativa some do site. Entrar de novo (login) reativa (ver AuthService.reativarSeInativa).
     */
    @Transactional
    public void inativar(Usuario logado, InativarContaDTO pedido, String ip) {
        Usuario usuario = recarregar(logado);
        if (usuario.getTipoPerfil() == TipoPerfil.ADMIN) {
            throw new AcessoNegadoException("A conta de administrador não pode ser inativada.");
        }
        conferirSenhaAtual(usuario, pedido.getSenhaAtual(), ip);
        usuario.setAtivo(false);
        usuarioRepository.save(usuario);
        sessaoService.encerrarTodas(usuario);
    }

    private Usuario recarregar(Usuario logado) {
        return usuarioRepository.findById(logado.getId()).orElseThrow(NaoAutenticadoException::new);
    }

    // Mesmo contador do login (IP + e-mail da conta): errar aqui ou no login soma no mesmo limite
    private void conferirSenhaAtual(Usuario usuario, String senhaAtual, String ip) {
        tentativas.verificarBloqueio(ip, usuario.getEmail());
        if (!passwordEncoder.matches(senhaAtual, usuario.getSenha())) {
            tentativas.registrarFalha(ip, usuario.getEmail());
            // 400, não 401: o login continua válido (401 faria o site deslogar a pessoa)
            throw new RegraNegocioException(SENHA_ATUAL_INCORRETA);
        }
        tentativas.registrarSucesso(ip, usuario.getEmail());
    }
}
