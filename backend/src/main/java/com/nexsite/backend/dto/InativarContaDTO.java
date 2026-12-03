package com.nexsite.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inativar a conta: pede a senha atual. */
public class InativarContaDTO {

    @NotBlank(message = "Informe a senha atual")
    @Size(max = 72, message = "A senha deve ter no máximo 72 caracteres")
    private String senhaAtual;

    public String getSenhaAtual() { return senhaAtual; }
    public void setSenhaAtual(String senhaAtual) { this.senhaAtual = senhaAtual; }
}
