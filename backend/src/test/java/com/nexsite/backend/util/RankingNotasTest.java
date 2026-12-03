package com.nexsite.backend.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Teste unitário da fórmula do ranking "Mais bem avaliadas". */
@DisplayName("Unitário: RankingNotas")
class RankingNotasTest {

    private static final double MEDIA_GERAL = 4.0;

    @Test
    @DisplayName("reproduz o exemplo do Javadoc: 10 avaliações nota 5 vencem 2 avaliações nota 5")
    void exemploDoJavadoc() {
        double dezAvaliacoes = RankingNotas.pontuacao(50, 10, MEDIA_GERAL);
        double duasAvaliacoes = RankingNotas.pontuacao(10, 2, MEDIA_GERAL);

        assertThat(dezAvaliacoes).isCloseTo(4.67, within(0.01));
        assertThat(duasAvaliacoes).isCloseTo(4.29, within(0.01));
        assertThat(dezAvaliacoes).isGreaterThan(duasAvaliacoes);
    }

    @Test
    @DisplayName("sem avaliações, a pontuação é a média geral do site")
    void semAvaliacoesFicaNaMediaGeral() {
        assertThat(RankingNotas.pontuacao(0, 0, MEDIA_GERAL)).isEqualTo(MEDIA_GERAL);
    }

    @Test
    @DisplayName("com muitas avaliações, a pontuação converge para a média real da empresa")
    void muitasAvaliacoesConvergemParaAMediaReal() {
        // 10.000 avaliações nota 2: a média geral (4,0) quase não pesa mais
        double pontuacao = RankingNotas.pontuacao(20_000, 10_000, MEDIA_GERAL);
        assertThat(pontuacao).isCloseTo(2.0, within(0.01));
    }

    @Test
    @DisplayName("uma única nota 5 não supera uma empresa consistente com muitas notas 4,8")
    void umaNotaCincoSozinhaNaoGaranteOTopo() {
        double umaNotaCinco = RankingNotas.pontuacao(5, 1, MEDIA_GERAL);           // média 5,0 com 1 avaliação
        double consistente = RankingNotas.pontuacao(48 * 5, 50, MEDIA_GERAL);      // média 4,8 com 50 avaliações
        assertThat(consistente).isGreaterThan(umaNotaCinco);
    }

    @Test
    @DisplayName("o peso do palpite inicial é de 5 avaliações")
    void pesoPrior() {
        assertThat(RankingNotas.PESO_PRIOR).isEqualTo(5);
    }
}
