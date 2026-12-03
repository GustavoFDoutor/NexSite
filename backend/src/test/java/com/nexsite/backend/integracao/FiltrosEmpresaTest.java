package com.nexsite.backend.integracao;

import com.nexsite.backend.dto.EmpresaResumoDTO;
import com.nexsite.backend.dto.FiltroEmpresa;
import com.nexsite.backend.dto.ResumoDTO;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.EmpresaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static com.nexsite.backend.model.Categoria.ALIMENTACAO;
import static com.nexsite.backend.model.Categoria.EDUCACAO;
import static com.nexsite.backend.model.Categoria.MARKETING;
import static com.nexsite.backend.model.Categoria.TECNOLOGIA;
import static org.assertj.core.api.Assertions.assertThat;

/** Integração: os filtros da busca, executados de verdade no PostgreSQL (EmpresaService + EmpresaSpecs + repositórios). */
@DisplayName("Integração: busca e filtros de empresas no PostgreSQL")
class FiltrosEmpresaTest extends TesteComBanco {

    @Autowired
    private EmpresaService empresaService;

    private Empresa padaria;
    private Empresa escola;
    private Empresa agencia;
    private Empresa lojaSp;

    @BeforeEach
    void cadastrarEmpresas() {
        padaria = criarEmpresa("Padaria Pão Quente", List.of(ALIMENTACAO), TipoEmpresa.LOJA, Estado.GO, "Goiânia",
                "5.00", "50.00", "Pães e bolos 100% artesanais");
        escola = criarEmpresa("Escola Saber", List.of(EDUCACAO, TECNOLOGIA), TipoEmpresa.PRESTADORA_SERVICOS, Estado.GO, "Anápolis",
                "300.00", "900.00", "Cursos de programação");
        agencia = criarEmpresa("Agência Criativa", List.of(MARKETING, TECNOLOGIA), TipoEmpresa.PRESTADORA_SERVICOS, Estado.GO, "Goiânia",
                "1000.00", "5000.00", "Marketing digital");
        lojaSp = criarEmpresa("Loja Virtual", List.of(Categoria.ECOMMERCE), TipoEmpresa.SITE, Estado.SP, "São Paulo",
                "20.00", "200.00", "Eletrônicos");
    }

    private List<String> buscar(FiltroEmpresa f) {
        return buscar(f, "nome");
    }

    private List<String> buscar(FiltroEmpresa f, String ordem) {
        return empresaService.buscar(f, ordem, 0, 50).conteudo().stream().map(EmpresaResumoDTO::nome).toList();
    }

    private static FiltroEmpresa texto(String q) {
        return new FiltroEmpresa(q, null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("texto: acha por nome, descrição e cidade, sem diferenciar maiúsculas")
    void buscaPorTexto() {
        assertThat(buscar(texto("PADARIA"))).containsExactly("Padaria Pão Quente");
        assertThat(buscar(texto("programação"))).containsExactly("Escola Saber");
        assertThat(buscar(texto("anápolis"))).containsExactly("Escola Saber");
    }

    @Test
    @DisplayName("texto e cidade não diferenciam acento: 'programacao' acha 'programação', 'goiania' acha 'Goiânia'")
    void semDiferencaDeAcento() {
        assertThat(buscar(texto("programacao"))).containsExactly("Escola Saber");
        assertThat(buscar(texto("pao quente"))).containsExactly("Padaria Pão Quente");
        assertThat(buscar(texto("AGENCIA"))).containsExactly("Agência Criativa");
        assertThat(buscar(texto("anapolis"))).containsExactly("Escola Saber");
        assertThat(buscar(texto("sao paulo"))).containsExactly("Loja Virtual");

        FiltroEmpresa cidade = new FiltroEmpresa(null, null, null, Estado.GO, "goiania", null, null, null, null);
        assertThat(buscar(cidade)).containsExactly("Agência Criativa", "Padaria Pão Quente");
        FiltroEmpresa cidadeComAcento = new FiltroEmpresa(null, null, null, null, "SÃO PAULO", null, null, null, null);
        assertThat(buscar(cidadeComAcento)).containsExactly("Loja Virtual");
    }

    @Test
    @DisplayName("texto: várias palavras precisam aparecer todas")
    void todasAsPalavras() {
        assertThat(buscar(texto("marketing goiânia"))).containsExactly("Agência Criativa");
        assertThat(buscar(texto("marketing anápolis"))).isEmpty();
    }

    @Test
    @DisplayName("texto: o nome da categoria ou do tipo também encontra (sem acento)")
    void buscaPorCategoriaETipo() {
        assertThat(buscar(texto("educacao"))).containsExactly("Escola Saber");
        assertThat(buscar(texto("tecnologia"))).containsExactly("Agência Criativa", "Escola Saber");
        assertThat(buscar(texto("site"))).containsExactly("Loja Virtual");
    }

    @Test
    @DisplayName("texto: % e _ digitados são procurados literalmente, não como curinga")
    void curingasEscapados() {
        assertThat(buscar(texto("100%"))).containsExactly("Padaria Pão Quente");
        assertThat(buscar(texto("%"))).containsExactly("Padaria Pão Quente");
        assertThat(buscar(texto("_"))).isEmpty();
    }

    @Test
    @DisplayName("categoria: considera também as categorias adicionais")
    void filtroDeCategoria() {
        FiltroEmpresa f = new FiltroEmpresa(null, List.of(TECNOLOGIA), null, null, null, null, null, null, null);
        assertThat(buscar(f)).containsExactly("Agência Criativa", "Escola Saber");
    }

    @Test
    void filtroDeTipoEstadoECidade() {
        assertThat(buscar(new FiltroEmpresa(null, null, List.of(TipoEmpresa.SITE, TipoEmpresa.LOJA), null, null, null, null, null, null)))
                .containsExactly("Loja Virtual", "Padaria Pão Quente");
        assertThat(buscar(new FiltroEmpresa(null, null, null, Estado.SP, null, null, null, null, null)))
                .containsExactly("Loja Virtual");
        assertThat(buscar(new FiltroEmpresa(null, null, null, null, "  GOIÂNIA ", null, null, null, null)))
                .containsExactly("Agência Criativa", "Padaria Pão Quente");
    }

    @Test
    @DisplayName("preço: a empresa entra se a faixa dela se sobrepõe à faixa pedida")
    void faixaDePreco() {
        FiltroEmpresa f = new FiltroEmpresa(null, null, null, null, null, new BigDecimal("40"), new BigDecimal("400"), null, null);
        // padaria 5–50, escola 300–900 e loja 20–200 se sobrepõem a 40–400; agência 1000–5000 não
        assertThat(buscar(f)).containsExactly("Escola Saber", "Loja Virtual", "Padaria Pão Quente");
    }

    @Test
    @DisplayName("nota mínima: usa a média arredondada que aparece na tela (3,95 passa em 4; 3,94 não)")
    void notaMinima() {
        List<Usuario> p = criarPessoas(50);
        // padaria: 19 notas 4 + uma nota 3 = 79/20 = 3,95 -> aparece "4,0"
        int[] media395 = new int[20];
        java.util.Arrays.fill(media395, 4);
        media395[19] = 3;
        avaliar(padaria, p, media395);
        // escola: 47 notas 4 + três notas 3 = 197/50 = 3,94 -> aparece "3,9"
        int[] media394 = new int[50];
        java.util.Arrays.fill(media394, 4);
        media394[47] = 3; media394[48] = 3; media394[49] = 3;
        avaliar(escola, p, media394);
        // agência: média 5. lojaSp: sem avaliações (fica de fora)
        avaliar(agencia, p, 5);

        FiltroEmpresa quatro = new FiltroEmpresa(null, null, null, null, null, null, null, new BigDecimal("4"), null);
        assertThat(buscar(quatro)).containsExactly("Agência Criativa", "Padaria Pão Quente");

        FiltroEmpresa tresVirgulaNove = new FiltroEmpresa(null, null, null, null, null, null, null, new BigDecimal("3.9"), null);
        assertThat(buscar(tresVirgulaNove)).containsExactly("Agência Criativa", "Escola Saber", "Padaria Pão Quente");

        // e a média mostrada na listagem confere
        EmpresaResumoDTO dtoPadaria = empresaService.buscar(texto("padaria"), "nome", 0, 10).conteudo().get(0);
        assertThat(dtoPadaria.notaMedia()).isEqualTo(4.0);
        assertThat(dtoPadaria.totalAvaliacoes()).isEqualTo(20);
    }

    @Test
    @DisplayName("favoritas: só as que o usuário favoritou, combinável com outro filtro")
    void soFavoritas() {
        Usuario maria = criarPessoa("Maria");
        favoritar(maria, padaria);
        favoritar(maria, lojaSp);

        assertThat(buscar(new FiltroEmpresa(null, null, null, null, null, null, null, null, maria.getId())))
                .containsExactly("Loja Virtual", "Padaria Pão Quente");
        assertThat(buscar(new FiltroEmpresa(null, null, null, Estado.GO, null, null, null, null, maria.getId())))
                .containsExactly("Padaria Pão Quente");
    }

    @Test
    @DisplayName("ordenações por nome, preço e mais recentes")
    void ordenacoes() {
        FiltroEmpresa todas = texto(null);
        assertThat(buscar(todas, "nome")).containsExactly("Agência Criativa", "Escola Saber", "Loja Virtual", "Padaria Pão Quente");
        assertThat(buscar(todas, "preco")).containsExactly("Padaria Pão Quente", "Loja Virtual", "Escola Saber", "Agência Criativa");
        assertThat(buscar(todas, "recentes")).containsExactly("Loja Virtual", "Agência Criativa", "Escola Saber", "Padaria Pão Quente");
    }

    @Test
    @DisplayName("paginação: total de elementos e de páginas")
    void paginacao() {
        var pagina = empresaService.buscar(texto(null), "nome", 1, 3);
        assertThat(pagina.totalElementos()).isEqualTo(4);
        assertThat(pagina.totalPaginas()).isEqualTo(2);
        assertThat(pagina.conteudo()).extracting(EmpresaResumoDTO::nome).containsExactly("Padaria Pão Quente");
    }

    @Test
    @DisplayName("resumo da home: empresa conta em cada uma das suas categorias, mas o total é de empresas")
    void resumo() {
        ResumoDTO resumo = empresaService.resumo();
        assertThat(resumo.total()).isEqualTo(4);
        assertThat(resumo.porCategoria().get("TECNOLOGIA")).isEqualTo(2);
        assertThat(resumo.porCategoria().get("EDUCACAO")).isEqualTo(1);
        assertThat(resumo.porCategoria().get("SAUDE")).isZero();
        assertThat(resumo.porCategoria()).hasSize(Categoria.values().length);
    }
}
