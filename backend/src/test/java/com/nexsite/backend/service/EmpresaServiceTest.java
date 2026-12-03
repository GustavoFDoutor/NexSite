package com.nexsite.backend.service;

import com.nexsite.backend.dto.FiltroEmpresa;
import com.nexsite.backend.dto.NotaResumo;
import com.nexsite.backend.exception.NaoEncontradoException;
import com.nexsite.backend.exception.RegraNegocioException;
import com.nexsite.backend.repository.AvaliacaoRepository;
import com.nexsite.backend.repository.EmpresaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Teste unitário das validações da busca (nada chega ao banco quando o filtro é inválido). */
@DisplayName("Unitário: EmpresaService (validação dos filtros)")
@ExtendWith(MockitoExtension.class)
class EmpresaServiceTest {

    @Mock
    private EmpresaRepository empresas;
    @Mock
    private AvaliacaoRepository avaliacoes;
    @InjectMocks
    private EmpresaService servico;

    private static FiltroEmpresa filtro(String q, String cidade, BigDecimal precoMin, BigDecimal precoMax, BigDecimal notaMin) {
        return new FiltroEmpresa(q, null, null, null, cidade, precoMin, precoMax, notaMin, null);
    }

    private void esperaErro(FiltroEmpresa f, String ordem, int pagina, String mensagem) {
        assertThatThrownBy(() -> servico.buscar(f, ordem, pagina, 10))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage(mensagem);
        verifyNoInteractions(empresas);
    }

    @Test
    void textoMuitoLongo() {
        esperaErro(filtro("a".repeat(101), null, null, null, null), "recentes", 0, "O texto da busca é muito longo.");
    }

    @Test
    void cidadeMuitoLonga() {
        esperaErro(filtro(null, "a".repeat(101), null, null, null), "recentes", 0, "O nome da cidade é muito longo.");
    }

    @Test
    void precoNegativo() {
        esperaErro(filtro(null, null, new BigDecimal("-1"), null, null), "recentes", 0, "A faixa de preço não pode ser negativa.");
    }

    @Test
    void precoMinMaiorQueMax() {
        esperaErro(filtro(null, null, new BigDecimal("10"), new BigDecimal("5"), null), "recentes", 0,
                "O preço mínimo não pode ser maior que o máximo.");
    }

    @ParameterizedTest(name = "notaMin={0} está fora de 1 a 5")
    @ValueSource(strings = {"0", "0.9", "5.1", "6"})
    void notaForaDaFaixa(String nota) {
        esperaErro(filtro(null, null, null, null, new BigDecimal(nota)), "recentes", 0, "A nota mínima deve estar entre 1 e 5.");
    }

    @Test
    void notaComDuasCasas() {
        esperaErro(filtro(null, null, null, null, new BigDecimal("4.25")), "recentes", 0,
                "A nota mínima deve ter no máximo uma casa decimal (ex.: 4 ou 4.5).");
    }

    @Test
    void paginaNegativa() {
        esperaErro(filtro(null, null, null, null, null), "recentes", -1, "Página inválida.");
    }

    @Test
    @DisplayName("página cujo deslocamento não cabe num int é recusada antes de chegar ao banco")
    void paginaAbsurda() {
        esperaErro(filtro(null, null, null, null, null), "recentes", 300_000_000, "Página inválida.");
    }

    @Test
    void ordemInvalida() {
        esperaErro(filtro(null, null, null, null, null), "qualquer", 0, "Ordenação inválida.");
    }

    @Test
    void perfilInexistente() {
        when(empresas.buscarVisivel(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servico.buscarPorId(99L)).isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    @DisplayName("NotaResumo: média com 1 casa decimal; sem avaliações fica nula")
    void notaResumo() {
        assertThat(NotaResumo.de(4.25, 4).media()).isEqualTo(4.3);
        assertThat(NotaResumo.de(3.94, 50).media()).isEqualTo(3.9);
        assertThat(NotaResumo.de(null, 0)).isEqualTo(NotaResumo.VAZIO);
        assertThat(NotaResumo.de(5.0, 0).media()).isNull();
    }
}
