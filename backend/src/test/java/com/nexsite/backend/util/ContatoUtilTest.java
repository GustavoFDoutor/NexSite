package com.nexsite.backend.util;

import com.nexsite.backend.exception.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Teste unitário da validação e padronização de site e telefone. */
@DisplayName("Unitário: ContatoUtil")
class ContatoUtilTest {

    @Nested
    @DisplayName("site")
    class Site {

        @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
        @CsvSource({
                "exemplo.com.br,                 https://exemplo.com.br",
                "www.exemplo.com.br/loja,        https://www.exemplo.com.br/loja",
                "https://exemplo.com.br,         https://exemplo.com.br",
                "http://exemplo.com,             http://exemplo.com",
                "HTTPS://Exemplo.com.br,         https://Exemplo.com.br",
                "'  https://exemplo.com.br  ',   https://exemplo.com.br"
        })
        void padroniza(String entrada, String esperado) {
            assertThat(ContatoUtil.normalizarSite(entrada)).isEqualTo(esperado);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void vazioViraNulo(String entrada) {
            assertThat(ContatoUtil.normalizarSite(entrada)).isNull();
        }

        @ParameterizedTest(name = "recusa \"{0}\"")
        @ValueSource(strings = {
                "javascript:alert(1)",               // vira link na página: só http(s) passa
                "JavaScript:alert(1)",
                "data:text/html,<script>alert(1)</script>",
                "ftp://exemplo.com",
                "mailto:contato@exemplo.com",
                "https://banco.com@site-falso.com",  // usuário embutido na URL
                "https://localhost",                 // sem ponto no domínio
                "https://.exemplo.com",
                "https://exemplo.com.",
                "exemplo com espaço.com"
        })
        void recusaInvalidos(String entrada) {
            assertThatThrownBy(() -> ContatoUtil.normalizarSite(entrada))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasMessageContaining("Site inválido");
        }

        @Test
        void recusaSiteComMaisDe200Caracteres() {
            String longo = "https://" + "a".repeat(190) + ".com.br";
            assertThatThrownBy(() -> ContatoUtil.normalizarSite(longo)).isInstanceOf(RegraNegocioException.class);
        }
    }

    @Nested
    @DisplayName("telefone")
    class Telefone {

        @ParameterizedTest(name = "\"{0}\" vira \"{1}\"")
        @CsvSource({
                "(62) 99999-8888,      62999998888",
                "62 3333-4444,         6233334444",
                "+55 62 99999-8888,    62999998888",
                "+55 (62) 3333-4444,   6233334444",
                "11987654321,          11987654321"
        })
        void padroniza(String entrada, String esperado) {
            assertThat(ContatoUtil.normalizarTelefone(entrada)).isEqualTo(esperado);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"  "})
        void vazioViraNulo(String entrada) {
            assertThat(ContatoUtil.normalizarTelefone(entrada)).isNull();
        }

        @ParameterizedTest(name = "recusa \"{0}\"")
        @ValueSource(strings = {
                "9999-8888",        // sem DDD
                "(62) 99999-88889", // dígitos demais
                "00000000000",      // todos iguais
                "(06) 99999-8888",  // DDD começando com 0
                "(60) 99999-8888",  // DDD terminando com 0
                "(62) 89999-8888",  // celular (11 dígitos) sem o 9
                "(62) 0333-4444",   // fixo começando com 0
                "(62) 1333-4444",   // fixo começando com 1
                "abc"
        })
        void recusaInvalidos(String entrada) {
            assertThatThrownBy(() -> ContatoUtil.normalizarTelefone(entrada))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasMessageContaining("Telefone inválido");
        }
    }
}
