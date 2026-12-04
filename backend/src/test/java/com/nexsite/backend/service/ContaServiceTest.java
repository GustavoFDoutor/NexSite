package com.nexsite.backend.service;

import com.nexsite.backend.dto.InativarContaDTO;
import com.nexsite.backend.dto.TrocaEmailDTO;
import com.nexsite.backend.dto.TrocaNomeDTO;
import com.nexsite.backend.dto.TrocaSenhaDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.MuitasTentativasException;
import com.nexsite.backend.exception.RegraNegocioException;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitário de trocar senha e e-mail (repositório, sessões e limite de tentativas simulados). */
@DisplayName("Unitário: ContaService")
@ExtendWith(MockitoExtension.class)
class ContaServiceTest {

    private static final String IP = "10.0.0.1";
    private static final String SENHA = "senha-forte-123";

    @Mock private UsuarioRepository usuarios;
    @Mock private LoginAttemptService tentativas;
    @Mock private SessaoService sessoes;

    private PasswordEncoder encoder;
    private ContaService servico;
    private Usuario maria;

    @BeforeEach
    void preparar() {
        encoder = new BCryptPasswordEncoder(4); // custo baixo: o teste fica rápido
        servico = new ContaService(usuarios, encoder, tentativas, sessoes);
        maria = Contas.pessoa(1);
        maria.setSenha(encoder.encode(SENHA));
        when(usuarios.findById(1L)).thenReturn(Optional.of(maria));
    }

    private static TrocaSenhaDTO senha(String atual, String nova) {
        TrocaSenhaDTO dto = new TrocaSenhaDTO();
        dto.setSenhaAtual(atual);
        dto.setNovaSenha(nova);
        return dto;
    }

    private static TrocaEmailDTO email(String atual, String novo) {
        TrocaEmailDTO dto = new TrocaEmailDTO();
        dto.setSenhaAtual(atual);
        dto.setNovoEmail(novo);
        return dto;
    }

    @Test
    @DisplayName("trocar senha: grava o hash BCrypt da nova e encerra as outras sessões")
    void trocaSenha() {
        servico.trocarSenha(maria, "token-daqui", senha(SENHA, "outra-senha-456"), IP);

        assertThat(encoder.matches("outra-senha-456", maria.getSenha())).isTrue();
        verify(usuarios).save(maria);
        verify(sessoes).encerrarOutras(maria, "token-daqui");
        verify(tentativas).registrarSucesso(IP, maria.getEmail());
    }

    @Test
    @DisplayName("senha atual errada: 'incorreta', falha registrada no limite do login e nada muda")
    void senhaAtualErrada() {
        String hashAntes = maria.getSenha();

        assertThatThrownBy(() -> servico.trocarSenha(maria, "t", senha("errada-123", "outra-senha-456"), IP))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A senha atual está incorreta.");
        verify(tentativas).registrarFalha(IP, maria.getEmail());
        verify(sessoes, never()).encerrarOutras(any(), any());
        assertThat(maria.getSenha()).isEqualTo(hashAntes);
    }

    @Test
    @DisplayName("bloqueado por excesso de erros: nem confere a senha")
    void bloqueado() {
        doThrow(new MuitasTentativasException(60)).when(tentativas).verificarBloqueio(IP, maria.getEmail());

        assertThatThrownBy(() -> servico.trocarEmail(maria, email(SENHA, "novo@exemplo.com"), IP))
                .isInstanceOf(MuitasTentativasException.class);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("nova senha igual à atual é recusada")
    void novaIgual() {
        assertThatThrownBy(() -> servico.trocarSenha(maria, "t", senha(SENHA, SENHA), IP))
                .hasMessage("A nova senha deve ser diferente da atual.");
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("trocar e-mail: padroniza em minúsculas e grava")
    void trocaEmail() {
        when(usuarios.existsByEmail("novo@exemplo.com")).thenReturn(false);

        String gravado = servico.trocarEmail(maria, email(SENHA, "  Novo@Exemplo.COM "), IP);

        assertThat(gravado).isEqualTo("novo@exemplo.com");
        assertThat(maria.getEmail()).isEqualTo("novo@exemplo.com");
        verify(usuarios).saveAndFlush(maria);
    }

    @Test
    @DisplayName("admin não troca o e-mail (vem do ADMIN_EMAIL): recusa antes de conferir a senha, e nada muda")
    void adminNaoTrocaEmail() {
        Usuario admin = maria; // a conta do @BeforeEach, aqui como administrador
        ReflectionTestUtils.setField(admin, "tipoPerfil", TipoPerfil.ADMIN);
        String emailAntes = admin.getEmail();

        assertThatThrownBy(() -> servico.trocarEmail(admin, email(SENHA, "novo@exemplo.com"), IP))
                .isInstanceOf(AcessoNegadoException.class)
                .hasMessage(ContaService.MSG_EMAIL_DO_ADMIN);
        assertThat(admin.getEmail()).isEqualTo(emailAntes);
        verify(usuarios, never()).saveAndFlush(any());
        verify(tentativas, never()).verificarBloqueio(any(), any()); // nem chega a conferir a senha
    }

    @Test
    @DisplayName("e-mail em uso ou igual ao atual é recusado")
    void emailRecusado() {
        when(usuarios.existsByEmail("joao@exemplo.com")).thenReturn(true);

        assertThatThrownBy(() -> servico.trocarEmail(maria, email(SENHA, "joao@exemplo.com"), IP))
                .hasMessage("Este e-mail já está em uso.");
        assertThatThrownBy(() -> servico.trocarEmail(maria, email(SENHA, maria.getEmail().toUpperCase()), IP))
                .hasMessage("O novo e-mail é igual ao atual.");
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("inativar: conta fica inativa e todas as sessões acabam")
    void inativa() {
        servico.inativar(maria, inativar(SENHA), IP);

        assertThat(maria.isAtivo()).isFalse();
        verify(usuarios).save(maria);
        verify(sessoes).encerrarTodas(maria);
    }

    @Test
    @DisplayName("inativar com senha errada: nada muda e a falha conta no limite do login")
    void inativarSenhaErrada() {
        assertThatThrownBy(() -> servico.inativar(maria, inativar("errada-123"), IP))
                .hasMessage("A senha atual está incorreta.");
        assertThat(maria.isAtivo()).isTrue();
        verify(tentativas).registrarFalha(IP, maria.getEmail());
        verify(sessoes, never()).encerrarTodas(any());
    }

    private static InativarContaDTO inativar(String atual) {
        InativarContaDTO dto = new InativarContaDTO();
        dto.setSenhaAtual(atual);
        return dto;
    }

    @Test
    @DisplayName("senha errada na troca de e-mail: nem consulta se o e-mail existe")
    void emailComSenhaErrada() {
        assertThatThrownBy(() -> servico.trocarEmail(maria, email("errada-123", "joao@exemplo.com"), IP))
                .hasMessage("A senha atual está incorreta.");
        verify(usuarios, never()).existsByEmail(any());
    }

    // ---------- CR-20: trocar o próprio nome ----------

    private static TrocaNomeDTO nome(String novo) {
        TrocaNomeDTO dto = new TrocaNomeDTO();
        dto.setNome(novo);
        return dto;
    }

    @Test
    @DisplayName("trocar nome (CR-20): grava com as regras do cadastro (espaços limpos e maiúsculas)")
    void trocaNome() {
        String gravado = servico.trocarNome(maria, nome("  maria   souza  "));

        assertThat(gravado).isEqualTo("Maria Souza");
        assertThat(maria.getNome()).isEqualTo("Maria Souza");
        verify(usuarios).save(maria);
    }

    @Test
    @DisplayName("trocar nome (CR-20): recusa nome sem sobrenome ou com números, sem gravar")
    void trocaNomeInvalido() {
        assertThatThrownBy(() -> servico.trocarNome(maria, nome("Maria")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Informe o nome completo (nome e sobrenome).");
        assertThatThrownBy(() -> servico.trocarNome(maria, nome("Maria 123")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O nome deve ter apenas letras.");
        assertThat(maria.getNome()).isEqualTo("Maria da Silva");
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("trocar nome (CR-20): empresa e admin não usam esta rota")
    void trocaNomeSoPessoa() {
        maria.setTipoPerfil(TipoPerfil.EMPRESA);
        assertThatThrownBy(() -> servico.trocarNome(maria, nome("Outro Nome")))
                .isInstanceOf(AcessoNegadoException.class)
                .hasMessage(ContaService.MSG_NOME_SO_PESSOA);
        maria.setTipoPerfil(TipoPerfil.ADMIN);
        assertThatThrownBy(() -> servico.trocarNome(maria, nome("Outro Nome")))
                .isInstanceOf(AcessoNegadoException.class);
        verify(usuarios, never()).save(any());
    }
}
