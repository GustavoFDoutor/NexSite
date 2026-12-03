package com.nexsite.backend.service;

import com.nexsite.backend.dto.CadastroDTO;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static com.nexsite.backend.model.Categoria.MARKETING;
import static com.nexsite.backend.model.Categoria.TECNOLOGIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Teste unitário do cadastro de contas (repositórios simulados). */
@DisplayName("Unitário: CadastroService")
@ExtendWith(MockitoExtension.class)
class CadastroServiceTest {

    private static final Clock AGORA = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private EmpresaRepository empresas;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private CadastroService servico;

    @BeforeEach
    void preparar() {
        servico = new CadastroService(usuarios, empresas, encoder, AGORA, 30);
    }

    private static CadastroDTO pessoa() {
        CadastroDTO dto = new CadastroDTO();
        dto.setNome("  Maria da Silva ");
        dto.setEmail("  Maria@Exemplo.com ");
        dto.setSenha("senha-forte-123");
        dto.setTipoPerfil(TipoPerfil.USUARIO);
        return dto;
    }

    private static CadastroDTO empresa() {
        CadastroDTO dto = new CadastroDTO();
        dto.setNome("Loja Exemplo");
        dto.setEmail("loja@exemplo.com");
        dto.setSenha("senha-forte-123");
        dto.setTipoPerfil(TipoPerfil.EMPRESA);
        dto.setCnpj("11.222.333/0001-81");
        dto.setCategorias(List.of(TECNOLOGIA, MARKETING));
        dto.setTipoEmpresa(TipoEmpresa.LOJA);
        dto.setEstado(Estado.GO);
        dto.setCidade("Goiânia");
        dto.setPrecoMin(new BigDecimal("10.00"));
        dto.setPrecoMax(new BigDecimal("90.00"));
        dto.setSite("loja.com.br");
        return dto;
    }

    @Test
    @DisplayName("pessoa: salva com e-mail minúsculo, nome sem espaços e senha em BCrypt")
    void cadastraPessoa() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        servico.registrarConta(pessoa());

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(salvo.capture());
        Usuario u = salvo.getValue();
        assertThat(u.getEmail()).isEqualTo("maria@exemplo.com");
        assertThat(u.getNome()).isEqualTo("Maria da Silva");
        assertThat(u.getTipoPerfil()).isEqualTo(TipoPerfil.USUARIO);
        assertThat(u.getSenha()).isNotEqualTo("senha-forte-123").startsWith("$2");
        assertThat(encoder.matches("senha-forte-123", u.getSenha())).isTrue();
        verifyNoInteractions(empresas); // pessoa não cria empresa
    }

    @Test
    @DisplayName("pessoa: exige nome e sobrenome, só com letras; nada é salvo quando falha")
    void pessoaPrecisaDeNomeCompleto() {
        CadastroDTO soNome = pessoa();
        soNome.setNome("Maria");
        assertThatThrownBy(() -> servico.registrarConta(soNome))
                .isInstanceOf(RegraNegocioException.class).hasMessage("Informe o nome completo (nome e sobrenome).");

        CadastroDTO simbolos = pessoa();
        simbolos.setNome("!!! ???");
        assertThatThrownBy(() -> servico.registrarConta(simbolos))
                .isInstanceOf(RegraNegocioException.class).hasMessage("O nome deve ter apenas letras.");

        verifyNoInteractions(usuarios, empresas);
    }

    @Test
    @DisplayName("empresa: o nome pode ter números e símbolos (ex.: 'Loja 25 & Cia')")
    void empresaNomeLivre() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        CadastroDTO dto = empresa();
        dto.setNome("Loja 25 & Cia");

        assertThat(servico.registrarConta(dto).getNome()).isEqualTo("Loja 25 & Cia");
    }

    @Test
    @DisplayName("pessoa: CNPJ e dados de empresa enviados por engano são ignorados")
    void pessoaIgnoraCnpj() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        CadastroDTO dto = pessoa();
        dto.setCnpj("11.111.111/1111-11"); // inválido, mas não importa para pessoa

        servico.registrarConta(dto);
        verifyNoInteractions(empresas);
    }

    @Test
    @DisplayName("empresa: cria o usuário e a empresa com os dados validados")
    void cadastraEmpresa() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        servico.registrarConta(empresa());

        ArgumentCaptor<Empresa> salva = ArgumentCaptor.forClass(Empresa.class);
        verify(empresas).save(salva.capture());
        Empresa e = salva.getValue();
        assertThat(e.getCnpj()).isEqualTo("11.222.333/0001-81");
        assertThat(e.getCategorias()).containsExactly(TECNOLOGIA, MARKETING);
        assertThat(e.getSite()).isEqualTo("https://loja.com.br");
        assertThat(e.getResponsavel().getTipoPerfil()).isEqualTo(TipoPerfil.EMPRESA);
        // começa no plano gratuito, que vale 30 dias a partir do cadastro
        assertThat(e.getPlano()).isEqualTo(Plano.GRATUITO);
        assertThat(e.getGratisAte()).isEqualTo(Instant.parse("2026-12-31T12:00:00Z"));
    }

    @Test
    void empresaSemCnpj() {
        CadastroDTO dto = empresa();
        dto.setCnpj("  ");
        assertThatThrownBy(() -> servico.registrarConta(dto))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O CNPJ é obrigatório para perfil empresarial.");
        verify(usuarios, never()).save(any());
    }

    @Test
    void empresaComCnpjInvalido() {
        CadastroDTO dto = empresa();
        dto.setCnpj("11.222.333/0001-82");
        assertThatThrownBy(() -> servico.registrarConta(dto))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("CNPJ inválido. Confira os números digitados.");
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("empresa com anúncio inválido não cria nada (a validação vem antes de gravar)")
    void empresaComAnuncioInvalido() {
        CadastroDTO dto = empresa();
        dto.setCategorias(List.of());
        assertThatThrownBy(() -> servico.registrarConta(dto)).isInstanceOf(RegraNegocioException.class);
        verify(usuarios, never()).save(any());
        verify(empresas, never()).save(any());
    }

    @Test
    void emailJaUsado() {
        when(usuarios.existsByEmail("maria@exemplo.com")).thenReturn(true);
        assertThatThrownBy(() -> servico.registrarConta(pessoa()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Este e-mail já está em uso.");
        verify(usuarios, never()).save(any());
    }

    @Test
    void cnpjJaCadastrado() {
        when(empresas.existsByCnpj("11.222.333/0001-81")).thenReturn(true);
        assertThatThrownBy(() -> servico.registrarConta(empresa()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Este CNPJ já está cadastrado.");
        verify(usuarios, never()).save(any());
    }
}
