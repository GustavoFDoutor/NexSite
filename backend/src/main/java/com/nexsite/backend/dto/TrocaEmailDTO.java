package com.nexsite.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Trocar o e-mail de login: pede a senha atual. */
public class TrocaEmailDTO {

    @NotBlank(message = "Informe a senha atual")
    @Size(max = 72, message = "A senha deve ter no máximo 72 caracteres")
    private String senhaAtual;

    @NotBlank(message = "Informe o novo e-mail")
    @Email(message = "Forneça um e-mail válido")
    @Size(max = 254, message = "E-mail muito longo")
    private String novoEmail;

    public String getSenhaAtual() { return senhaAtual; }
    public void setSenhaAtual(String senhaAtual) { this.senhaAtual = senhaAtual; }

    public String getNovoEmail() { return novoEmail; }
    // Tira os espaços já na entrada, antes do @Email (espaço colado sem querer não deve dar "e-mail inválido")
    public void setNovoEmail(String novoEmail) { this.novoEmail = novoEmail == null ? null : novoEmail.trim(); }
}
