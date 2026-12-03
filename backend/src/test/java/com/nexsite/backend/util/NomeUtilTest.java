package com.nexsite.backend.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário da abreviação do nome de quem avalia (privacidade). */
@DisplayName("Unitário: NomeUtil")
class NomeUtilTest {

    @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
    @CsvSource({
            "Maria da Silva,       Maria S.",
            "Maria,                Maria",
            "'  João   souza  ',   João S.",
            "Ana Élida,            Ana É.",
            "carla mendes,         Carla M.",
            "élida,                Élida"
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

    @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "carla mendes              | Carla Mendes",
            "maria da silva e souza    | Maria da Silva e Souza",
            "ana-clara d'ávila         | Ana-Clara D'Ávila",
            "élida dos santos          | Élida dos Santos",
            "da silva maria            | Da Silva Maria",
            "McDonald souza            | McDonald souza",
            "Maria da Silva            | Maria da Silva",
            "JOÃO SOUZA                | JOÃO SOUZA",
            "maria da                  | Maria Da",
            "ana de souza e            | Ana de Souza E",
            "ivan silva                | Ivan Silva"
    })
    void capitaliza(String nome, String esperado) {
        assertThat(NomeUtil.capitalizar(nome)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("o resultado não muda com o idioma do servidor (em turco, \"i\" maiúsculo viraria \"İ\")")
    void naoDependeDoIdiomaDoServidor() {
        Locale antes = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            assertThat(NomeUtil.capitalizar("ivan silva")).isEqualTo("Ivan Silva");
            assertThat(NomeUtil.abreviar("ivan isidoro")).isEqualTo("Ivan I.");
        } finally {
            Locale.setDefault(antes);
        }
    }

    @Test
    @DisplayName("um \"$\" ou \"\\\" no texto não quebra a troca de letras")
    void simbolosDeTrocaNaoQuebram() {
        assertThat(NomeUtil.capitalizar("a$1 b\\c")).isEqualTo("A$1 B\\c");
    }
}
