package com.nexsite.backend.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário do cálculo dos dígitos verificadores do CNPJ (numérico e alfanumérico). */
@DisplayName("Unitário: CnpjValidator")
class CnpjValidatorTest {

    @ParameterizedTest(name = "válido: {0}")
    @ValueSource(strings = {
            "11.222.333/0001-81",  // numérico com máscara
            "11222333000181",      // numérico sem máscara
            "11.444.777/0001-61",
            "12.ABC.345/01DE-35",  // exemplo oficial da Receita para o CNPJ alfanumérico
            "12ABC34501DE35",      // alfanumérico sem máscara
            "12.abc.345/01de-35"   // minúsculas viram maiúsculas
    })
    void aceitaCnpjsValidos(String cnpj) {
        assertThat(CnpjValidator.isValido(cnpj)).isTrue();
    }

    @ParameterizedTest(name = "inválido: \"{0}\"")
    @ValueSource(strings = {
            "11.222.333/0001-82",  // segundo dígito verificador errado
            "11.222.333/0001-71",  // primeiro dígito verificador errado
            "12.ABC.345/01DE-36",  // alfanumérico com DV errado
            "1122233300018",       // 13 caracteres
            "112223330001811",     // 15 caracteres
            "112223330001A1",      // letra no dígito verificador
            "11.222.333/0001-8X",
            "11 222 333 0001 81",  // espaço não é máscara aceita
            "00000000000000",      // todos iguais: passa na conta, mas não existe
            "11111111111111",
            "AAAAAAAAAAAA00"
    })
    void recusaCnpjsInvalidos(String cnpj) {
        assertThat(CnpjValidator.isValido(cnpj)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void recusaNuloOuVazio(String cnpj) {
        assertThat(CnpjValidator.isValido(cnpj)).isFalse();
    }

    @Test
    @DisplayName("todo CNPJ gerado pelo auxiliar de testes é válido (o auxiliar é usado nos testes de integração)")
    void geradorDeTestesProduzCnpjsValidos() {
        for (int i = 1; i <= 200; i++) {
            assertThat(CnpjsDeTeste.gerar(i)).satisfies(c -> assertThat(CnpjValidator.isValido(c)).isTrue());
        }
    }
}
