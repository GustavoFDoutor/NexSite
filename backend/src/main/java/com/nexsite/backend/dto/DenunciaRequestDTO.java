package com.nexsite.backend.dto;

import com.nexsite.backend.model.MotivoDenuncia;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Pedido de denúncia: {"motivo": "OFENSIVA", "detalhe": "opcional, até 300 caracteres"}. */
public class DenunciaRequestDTO {

    @NotNull(message = "Escolha o motivo da denúncia")
    private MotivoDenuncia motivo;

    @Size(max = 300, message = "O detalhe da denúncia pode ter no máximo 300 caracteres")
    private String detalhe;

    public MotivoDenuncia getMotivo() { return motivo; }
    public void setMotivo(MotivoDenuncia motivo) { this.motivo = motivo; }

    public String getDetalhe() { return detalhe; }
    public void setDetalhe(String detalhe) { this.detalhe = detalhe; }
}
