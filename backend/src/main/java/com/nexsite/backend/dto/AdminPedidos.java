package com.nexsite.backend.dto;

import com.nexsite.backend.model.Plano;
import jakarta.validation.constraints.NotNull;

/** Corpos dos pedidos que mudam algo na área do administrador. */
public final class AdminPedidos {

    private AdminPedidos() {}

    /** {"plano": "GRATUITO", "diasGratis": 15}. diasGratis só vale (e é obrigatório) no gratuito. */
    public static class TrocaPlano {
        @NotNull(message = "Escolha um plano")
        private Plano plano;
        private Integer diasGratis;

        public Plano getPlano() { return plano; }
        public void setPlano(Plano plano) { this.plano = plano; }
        public Integer getDiasGratis() { return diasGratis; }
        public void setDiasGratis(Integer diasGratis) { this.diasGratis = diasGratis; }
    }

    /** {"suspensa": true} suspende a conta; false reativa. */
    public static class Suspensao {
        @NotNull(message = "Informe se a conta fica suspensa")
        private Boolean suspensa;

        public Boolean getSuspensa() { return suspensa; }
        public void setSuspensa(Boolean suspensa) { this.suspensa = suspensa; }
    }

    /** {"oculta": true} esconde a avaliação; false a mostra de novo (é o "Manter" das denúncias). */
    public static class Ocultacao {
        @NotNull(message = "Informe se a avaliação fica oculta")
        private Boolean oculta;

        public Boolean getOculta() { return oculta; }
        public void setOculta(Boolean oculta) { this.oculta = oculta; }
    }
}
