package com.nexsite.backend.integracao;

import com.nexsite.backend.dto.EmpresaResumoDTO;
import com.nexsite.backend.dto.FiltroEmpresa;
import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.EmpresaService;
import com.nexsite.backend.util.RankingNotas;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integração: a ordenação "mais bem avaliadas" calculada pelo PostgreSQL (EmpresaSpecs.ordenarPorNota)
 * precisa ser IGUAL à da fórmula Java (RankingNotas). Se alguém mudar um lado e esquecer o outro, este teste falha.
 */
@DisplayName("Integração: ranking SQL = fórmula Java")
class RankingParidadeTest extends TesteComBanco {

    private static final FiltroEmpresa SEM_FILTRO = new FiltroEmpresa(null, null, null, null, null, null, null, null, null);

    @Autowired
    private EmpresaService empresaService;

    @Test
    @DisplayName("a ordem devolvida pelo banco é a mesma calculada em Java, incluindo empates e empresas sem avaliação")
    void ordemDoBancoIgualAJava() {
        List<Usuario> p = criarPessoas(12);

        avaliar(criarEmpresa("Uma nota cinco"), p, 5);
        avaliar(criarEmpresa("Dez notas cinco"), p, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        avaliar(criarEmpresa("Quase tudo quatro"), p, 4, 4, 4, 4, 4, 5);
        criarEmpresa("Sem avaliacao A");
        avaliar(criarEmpresa("Dois tres"), p, 3, 3);
        avaliar(criarEmpresa("Dois cincos"), p, 5, 5);
        avaliar(criarEmpresa("Empate X"), p, 4, 5);   // mesma soma e total que Empate Y:
        avaliar(criarEmpresa("Empate Y"), p, 5, 4);   // desempata pela mais recente
        avaliar(criarEmpresa("Tudo um"), p, 1, 1, 1, 1, 1, 1, 1, 1);
        criarEmpresa("Sem avaliacao B");
        avaliar(criarEmpresa("Doze notas quatro"), p, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4);

        List<Long> doBanco = empresaService.buscar(SEM_FILTRO, "melhores", 0, 50)
                .conteudo().stream().map(EmpresaResumoDTO::id).toList();

        List<Long> calculadoEmJava = ordemEsperadaEmJava();

        assertThat(doBanco).hasSize(11).containsExactlyElementsOf(calculadoEmJava);

        // Prova de que o cenário é útil: com a média simples a ordem seria outra
        // (ex.: "Uma nota cinco" iria para o topo). Logo, o teste detectaria se o SQL usasse média simples.
        assertThat(doBanco).isNotEqualTo(ordemPorMediaSimples());
    }

    @Test
    @DisplayName("a paginação do ranking não repete nem pula empresas")
    void paginacaoEstavel() {
        List<Usuario> p = criarPessoas(3);
        for (int i = 0; i < 7; i++) {
            Empresa e = criarEmpresa("Empresa " + i);
            if (i % 2 == 0) avaliar(e, p, 4, 4);  // várias com a mesma pontuação: o desempate decide
        }

        List<Long> todas = empresaService.buscar(SEM_FILTRO, "melhores", 0, 50).conteudo().stream().map(EmpresaResumoDTO::id).toList();
        List<Long> porPaginas = new java.util.ArrayList<>();
        for (int pagina = 0; pagina < 3; pagina++) {
            empresaService.buscar(SEM_FILTRO, "melhores", pagina, 3).conteudo().forEach(e -> porPaginas.add(e.id()));
        }

        assertThat(porPaginas).containsExactlyElementsOf(todas).doesNotHaveDuplicates();
    }

    // ---------- a mesma regra, escrita em Java ----------

    private record Linha(Empresa empresa, long soma, long total) {}

    private List<Linha> linhas() {
        Map<Long, List<Avaliacao>> porEmpresa = avaliacoes.findAll().stream()
                .collect(Collectors.groupingBy(a -> a.getEmpresa().getId()));
        return empresas.findAll().stream().map(e -> {
            List<Avaliacao> lista = porEmpresa.getOrDefault(e.getId(), List.of());
            return new Linha(e, lista.stream().mapToLong(Avaliacao::getNota).sum(), lista.size());
        }).toList();
    }

    private List<Long> ordemEsperadaEmJava() {
        double mediaGeral = avaliacoes.mediaGeral();
        Comparator<Linha> regra = Comparator
                .comparing((Linha l) -> l.total() == 0)                                                  // 1. sem avaliação vai para o fim
                .thenComparing(l -> RankingNotas.pontuacao(l.soma(), l.total(), mediaGeral), Comparator.reverseOrder()) // 2. maior pontuação
                .thenComparing(Linha::total, Comparator.reverseOrder())                                   // 3. mais avaliações
                .thenComparing((Linha l) -> l.empresa().getCriadoEm(), Comparator.reverseOrder())         // 4. mais recente
                .thenComparing((Linha l) -> l.empresa().getId(), Comparator.reverseOrder());              //    e o id
        return linhas().stream().sorted(regra).map(l -> l.empresa().getId()).toList();
    }

    private List<Long> ordemPorMediaSimples() {
        return linhas().stream()
                .sorted(Comparator
                        .comparing((Linha l) -> l.total() == 0)
                        .thenComparing(l -> l.total() == 0 ? 0 : (double) l.soma() / l.total(), Comparator.reverseOrder())
                        .thenComparing((Linha l) -> l.empresa().getId(), Comparator.reverseOrder()))
                .map(l -> l.empresa().getId()).toList();
    }
}
