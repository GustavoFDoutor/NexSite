package com.nexsite.backend.util;

import com.nexsite.backend.model.Estado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Unitário: Municipios (lista do IBGE)")
class MunicipiosTest {

    @Test
    @DisplayName("a lista tem todos os municípios do Brasil")
    void listaCompleta() {
        assertThat(Municipios.total()).isEqualTo(5571);
        for (Estado uf : Estado.values()) {
            assertThat(Municipios.nomeOficial(uf, "cidade que não existe")).isEmpty();
        }
        assertThat(Municipios.nomeOficial(Estado.DF, "Brasília")).contains("Brasília");
    }

    @Test
    @DisplayName("ignora acento, maiúsculas e espaços, e devolve o nome oficial")
    void nomeOficial() {
        assertThat(Municipios.nomeOficial(Estado.GO, "  goiania ")).contains("Goiânia");
        assertThat(Municipios.nomeOficial(Estado.RO, "alta floresta d'oeste")).contains("Alta Floresta D'Oeste");
        assertThat(Municipios.nomeOficial(Estado.GO, "São Paulo")).isEmpty();
        assertThat(Municipios.nomeOficial(null, "Goiânia")).isEmpty();
        assertThat(Municipios.nomeOficial(Estado.GO, null)).isEmpty();
    }
}
