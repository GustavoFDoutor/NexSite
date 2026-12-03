package com.nexsite.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.util.List;

/**
 * Painel de desempenho da empresa: o período escolhido (7 ou 30 dias, terminando hoje),
 * o período anterior do mesmo tamanho (para comparar) e as visitas e cliques de cada dia.
 */
public record DesempenhoDTO(int dias, LocalDate de, LocalDate ate, Totais atual, Totais anterior, List<Dia> porDia) {

    public record Totais(int visitas, int site, int whatsapp, int ligar) {
        @JsonProperty("cliques")
        public int cliques() { return site + whatsapp + ligar; }
    }

    public record Dia(LocalDate dia, int visitas, int cliques) {}
}
