package com.nexsite.backend.dto;

import com.nexsite.backend.model.Plano;
import jakarta.validation.constraints.NotNull;

/** Pedido de troca de plano: {"plano": "NORMAL"} ou {"plano": "PATROCINADO"}. */
public class PlanoDTO {

    @NotNull(message = "Escolha um plano")
    private Plano plano;

    public Plano getPlano() { return plano; }
    public void setPlano(Plano plano) { this.plano = plano; }
}
