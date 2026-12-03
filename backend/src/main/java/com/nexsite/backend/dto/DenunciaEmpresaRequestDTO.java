package com.nexsite.backend.dto;

import com.nexsite.backend.model.MotivoDenunciaEmpresa;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Pedido de denúncia de empresa: {"motivo": "FOTO", "detalhe": "opcional, até 300 caracteres"}. */
public class DenunciaEmpresaRequestDTO {

    @NotNull(message = "Escolha o motivo da denúncia")
    private MotivoDenunciaEmpresa motivo;

    @Size(max = 300, message = "O detalhe da denúncia pode ter no máximo 300 caracteres")
    private String detalhe;

    public MotivoDenunciaEmpresa getMotivo() { return motivo; }
    public void setMotivo(MotivoDenunciaEmpresa motivo) { this.motivo = motivo; }

    public String getDetalhe() { return detalhe; }
    public void setDetalhe(String detalhe) { this.detalhe = detalhe; }
}
