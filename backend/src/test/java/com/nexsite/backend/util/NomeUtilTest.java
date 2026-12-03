package com.nexsite.backend.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário da abreviação do nome de quem avalia (privacidade). */
@DisplayName("Unitário: NomeUtil")
class NomeUtilTest {

    @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
    @CsvSource({
            "Maria da Silva,       Maria S.",
            "Maria,                Maria",
            "'  João   souza  ',   João S.",
            "Ana Élida,            Ana É."
    })
    void abrevia(String nome, String esperado) {
        assertThat(NomeUtil.abreviar(nome)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "\"{0}\" é nome completo")
    @ValueSource(strings = {"Ana Souza", "Maria da Silva", "  João   Souza ", "Ana-Clara D'Ávila", "José Júnior Jr."})
    void nomeCompleto(String nome) {
        assertThat(NomeUtil.temSoLetras(nome)).isTrue();
        assertThat(NomeUtil.ehNomeCompleto(nome)).isTrue();
    }

    @ParameterizedTest(name = "\"{0}\" não é nome completo")
    @NullAndEmptySource
    @ValueSource(strings = {"Maria", "Ana S.", "A B", "   "})
    void naoEhNomeCompleto(String nome) {
        assertThat(NomeUtil.ehNomeCompleto(nome)).isFalse();
    }

    @ParameterizedTest(name = "\"{0}\" tem algo além de letras")
    @ValueSource(strings = {"!!!", "Ana 123", "Ana Souza2", "Ana @Souza", "-Ana Souza"})
    void soLetras(String nome) {
        assertThat(NomeUtil.temSoLetras(nome)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void semNomeViraUsuario(String nome) {
        assertThat(NomeUtil.abreviar(nome)).isEqualTo("Usuário");
    }
}
