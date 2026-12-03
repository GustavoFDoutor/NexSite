package com.nexsite.backend.service;

import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static com.nexsite.backend.model.Categoria.DESIGN;
import static com.nexsite.backend.model.Categoria.MARKETING;
import static com.nexsite.backend.model.Categoria.SAUDE;
import static com.nexsite.backend.model.Categoria.TECNOLOGIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Teste unitário da regra única do anúncio (a mesma do cadastro e da edição). */
@DisplayName("Unitário: EmpresaDados")
class EmpresaDadosTest {

    private static final BigDecimal CEM = new BigDecimal("100.00");
    private static final BigDecimal QUINHENTOS = new BigDecimal("500.00");

    /** Todos os campos válidos; cada teste troca só o campo que interessa. */
    private static EmpresaDados validar(List<Categoria> categorias, TipoEmpresa tipo, Estado estado, String cidade,
                                        BigDecimal min, BigDecimal max) {
        return EmpresaDados.validar(categorias, tipo, estado, cidade, min, max, "Descrição", "exemplo.com.br", "(62) 99999-8888");
    }

    private static void esperaErro(Runnable acao, String mensagem) {
        assertThatThrownBy(acao::run).isInstanceOf(RegraNegocioException.class).hasMessage(mensagem);
    }

    @Test
    @DisplayName("dados válidos são padronizados e aplicados na empresa")
    void dadosValidosSaoAplicados() {
        EmpresaDados dados = EmpresaDados.validar(List.of(TECNOLOGIA, MARKETING), TipoEmpresa.LOJA, Estado.GO,
                "  aparecida   de goiania ", CEM, QUINHENTOS, "  Loja de informática  ", "exemplo.com.br", "(62) 99999-8888");
        Empresa empresa = new Empresa();

        dados.aplicarEm(empresa);

        assertThat(empresa.getCategoria()).isEqualTo(TECNOLOGIA);              // a primeira vira a principal
        assertThat(empresa.getCategorias()).containsExactly(TECNOLOGIA, MARKETING);
        assertThat(empresa.getTipo()).isEqualTo(TipoEmpresa.LOJA);
        assertThat(empresa.getEstado()).isEqualTo(Estado.GO);
        assertThat(empresa.getCidade()).isEqualTo("Aparecida de Goiânia");     // nome oficial do IBGE
        assertThat(empresa.getPrecoMin()).isEqualTo(CEM);
        assertThat(empresa.getPrecoMax()).isEqualTo(QUINHENTOS);
        assertThat(empresa.getDescricao()).isEqualTo("Loja de informática");
        assertThat(empresa.getSite()).isEqualTo("https://exemplo.com.br");
        assertThat(empresa.getTelefone()).isEqualTo("62999998888");
    }

    @Test
    @DisplayName("descrição, site e telefone vazios viram nulos")
    void opcionaisVaziosViramNulos() {
        EmpresaDados dados = EmpresaDados.validar(List.of(SAUDE), TipoEmpresa.SITE, Estado.SP, "São Paulo",
                CEM, CEM, "   ", "", null);
        Empresa empresa = new Empresa();
        dados.aplicarEm(empresa);

        assertThat(empresa.getDescricao()).isNull();
        assertThat(empresa.getSite()).isNull();
        assertThat(empresa.getTelefone()).isNull();
    }

    @Test
    @DisplayName("preço mínimo igual ao máximo é aceito")
    void precoIgualEhAceito() {
        assertThat(validar(List.of(SAUDE), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, CEM)).isNotNull();
    }

    @Test
    void exigePeloMenosUmaCategoria() {
        esperaErro(() -> validar(List.of(), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Escolha pelo menos uma categoria para a empresa.");
        esperaErro(() -> validar(null, TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Escolha pelo menos uma categoria para a empresa.");
    }

    @Test
    void recusaCategoriaNula() {
        esperaErro(() -> validar(Arrays.asList(TECNOLOGIA, null), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Categoria inválida.");
    }

    @Test
    void recusaMaisDeTresCategorias() {
        esperaErro(() -> validar(List.of(TECNOLOGIA, MARKETING, DESIGN, SAUDE), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Escolha no máximo 3 categorias.");
    }

    @Test
    void recusaCategoriasRepetidas() {
        esperaErro(() -> validar(List.of(TECNOLOGIA, TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Escolha categorias diferentes entre si.");
    }

    @Test
    void exigeTipo() {
        esperaErro(() -> validar(List.of(TECNOLOGIA), null, Estado.GO, "Goiânia", CEM, QUINHENTOS),
                "Informe se a empresa é prestadora de serviços, loja ou site.");
    }

    @Test
    void exigeEstadoECidade() {
        String msg = "Informe o estado e a cidade da empresa.";
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, null, "Goiânia", CEM, QUINHENTOS), msg);
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, null, CEM, QUINHENTOS), msg);
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "   ", CEM, QUINHENTOS), msg);
    }

    @Test
    @DisplayName("cidade precisa existir no estado escolhido (lista do IBGE)")
    void cidadeDoEstado() {
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Cidade Inventada", CEM, QUINHENTOS),
                "Cidade não encontrada no estado GO. Confira o nome.");
        // São Paulo existe, mas não em Goiás
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "São Paulo", CEM, QUINHENTOS),
                "Cidade não encontrada no estado GO. Confira o nome.");

        Empresa empresa = new Empresa();
        validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.SP, "SAO PAULO", CEM, QUINHENTOS).aplicarEm(empresa);
        assertThat(empresa.getCidade()).isEqualTo("São Paulo");
    }

    @Test
    void exigeFaixaDePreco() {
        String msg = "Informe a faixa de preço (mínimo e máximo).";
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Goiânia", null, QUINHENTOS), msg);
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, null), msg);
    }

    @Test
    void recusaPrecoMaximoMenorQueMinimo() {
        esperaErro(() -> validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Goiânia", QUINHENTOS, CEM),
                "O preço máximo não pode ser menor que o mínimo.");
    }

    @Test
    @DisplayName("site inválido é barrado na validação, antes de mexer na empresa")
    void siteInvalidoBarra() {
        assertThatThrownBy(() -> EmpresaDados.validar(List.of(TECNOLOGIA), TipoEmpresa.LOJA, Estado.GO, "Goiânia",
                CEM, QUINHENTOS, null, "javascript:alert(1)", null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Site inválido");
    }

    @Test
    @DisplayName("a lista de categorias guardada é uma cópia: mudar a original depois não afeta")
    void guardaCopiaDasCategorias() {
        List<Categoria> original = new java.util.ArrayList<>(List.of(TECNOLOGIA));
        EmpresaDados dados = validar(original, TipoEmpresa.LOJA, Estado.GO, "Goiânia", CEM, QUINHENTOS);
        original.add(MARKETING);

        Empresa empresa = new Empresa();
        dados.aplicarEm(empresa);
        assertThat(empresa.getCategorias()).containsExactly(TECNOLOGIA);
    }
}
