package com.nexsite.backend.service;

import com.nexsite.backend.dto.EmpresaEdicaoDTO;
import com.nexsite.backend.dto.MinhaEmpresaDTO;
import com.nexsite.backend.exception.AcessoNegadoException;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.EmpresaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.nexsite.backend.model.Categoria.DESIGN;
import static com.nexsite.backend.model.Categoria.SAUDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Teste unitário da edição da empresa pelo próprio dono. */
@DisplayName("Unitário: EmpresaEdicaoService")
@ExtendWith(MockitoExtension.class)
class EmpresaEdicaoServiceTest {

    @Mock
    private EmpresaRepository empresas;
    private EmpresaEdicaoService servico;

    static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");

    @BeforeEach
    void preparar() {
        servico = new EmpresaEdicaoService(empresas, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private final Usuario dono = Contas.contaEmpresa(2);
    private final Empresa empresa = Contas.empresaDe(dono, 10);

    private static EmpresaEdicaoDTO edicao() {
        EmpresaEdicaoDTO p = new EmpresaEdicaoDTO();
        p.setNome("  Nome Novo ");
        p.setCategorias(List.of(DESIGN, SAUDE));
        p.setTipoEmpresa(TipoEmpresa.SITE);
        p.setEstado(Estado.SP);
        p.setCidade("Campinas");
        p.setPrecoMin(new BigDecimal("1.00"));
        p.setPrecoMax(new BigDecimal("2.00"));
        p.setDescricao("Nova descrição");
        p.setSite("https://novo.com.br");
        p.setTelefone("(19) 3333-4444");
        return p;
    }

    @Test
    @DisplayName("atualiza todos os campos editáveis e mantém o CNPJ")
    void atualiza() {
        when(empresas.buscarDoResponsavel(2L)).thenReturn(Optional.of(empresa));
        when(empresas.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));

        MinhaEmpresaDTO dto = servico.atualizar(dono, edicao());

        assertThat(dto.nome()).isEqualTo("Nome Novo");
        assertThat(dto.cnpj()).isEqualTo("11.222.333/0001-81");
        assertThat(dto.categorias()).extracting("valor").containsExactly("DESIGN", "SAUDE");
        assertThat(dto.tipo()).isEqualTo("SITE");
        assertThat(dto.estado()).isEqualTo("SP");
        assertThat(dto.cidade()).isEqualTo("Campinas");
        assertThat(dto.telefone()).isEqualTo("1933334444");
    }

    @Test
    @DisplayName("dado inválido não altera nada na empresa (valida tudo antes)")
    void invalidoNaoAltera() {
        when(empresas.buscarDoResponsavel(2L)).thenReturn(Optional.of(empresa));
        EmpresaEdicaoDTO p = edicao();
        p.setTelefone("123"); // inválido: é o último a ser validado

        assertThatThrownBy(() -> servico.atualizar(dono, p)).isInstanceOf(RegraNegocioException.class);
        assertThat(empresa.getCidade()).isEqualTo("Goiânia");
        assertThat(empresa.getResponsavel().getNome()).isEqualTo("Loja Exemplo");
        verify(empresas, never()).save(any());
    }

    @Test
    @DisplayName("conta de pessoa não edita empresa (403)")
    void pessoaNaoEdita() {
        assertThatThrownBy(() -> servico.atualizar(Contas.pessoa(1), edicao()))
                .isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(empresas);
    }

    @Test
    @DisplayName("conta de empresa sem empresa vinculada dá 404")
    void semEmpresa() {
        when(empresas.buscarDoResponsavel(2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servico.minha(dono)).isInstanceOf(NaoEncontradoException.class);
    }

    // ---------- plano ----------

    @Test
    @DisplayName("plano: a empresa escolhe Normal ou Patrocinado; o prazo do gratuito some")
    void trocaPlano() {
        empresa.setPlano(Plano.GRATUITO);
        empresa.setGratisAte(AGORA.minusSeconds(60)); // já tinha vencido
        when(empresas.buscarDoResponsavel(2L)).thenReturn(Optional.of(empresa));
        when(empresas.save(empresa)).thenReturn(empresa);

        MinhaEmpresaDTO dto = servico.trocarPlano(dono, Plano.PATROCINADO);

        assertThat(empresa.getPlano()).isEqualTo(Plano.PATROCINADO);
        assertThat(empresa.getGratisAte()).isNull();
        assertThat(dto.planoRotulo()).isEqualTo("Patrocinado");
        assertThat(dto.gratisVencido()).isFalse();
        assertThat(dto.noSite()).isTrue();
    }

    @Test
    @DisplayName("plano: não dá para voltar para o gratuito, e pessoa não tem plano")
    void planoRecusado() {
        assertThatThrownBy(() -> servico.trocarPlano(dono, Plano.GRATUITO))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O plano gratuito só vale no começo. Escolha Normal ou Patrocinado.");
        assertThatThrownBy(() -> servico.trocarPlano(Contas.pessoa(1), Plano.NORMAL))
                .isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(empresas);
    }

    @Test
    @DisplayName("minha empresa mostra o prazo do gratuito e avisa quando ele acabou")
    void prazoDoGratuito() {
        empresa.setPlano(Plano.GRATUITO);
        empresa.setGratisAte(AGORA.plusSeconds(3600));
        when(empresas.buscarDoResponsavel(2L)).thenReturn(Optional.of(empresa));

        MinhaEmpresaDTO emDia = servico.minha(dono);
        assertThat(emDia.gratisAte()).isEqualTo("2026-12-01T13:00:00Z");
        assertThat(emDia.gratisVencido()).isFalse();
        assertThat(emDia.noSite()).isTrue();

        empresa.setGratisAte(AGORA); // acabou agora
        MinhaEmpresaDTO vencido = servico.minha(dono);
        assertThat(vencido.gratisVencido()).isTrue();
        assertThat(vencido.noSite()).isFalse();
    }
}
