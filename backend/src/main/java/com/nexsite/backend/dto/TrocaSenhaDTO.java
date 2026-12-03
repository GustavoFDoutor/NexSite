package com.nexsite.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Trocar a senha: pede a senha atual (um token roubado sozinho não basta para tomar a conta). */
public class TrocaSenhaDTO {

    @NotBlank(message = "Informe a senha atual")
    @Size(max = 72, message = "A senha deve ter no máximo 72 caracteres")
    private String senhaAtual;

    // Mesma regra do cadastro (72 é o limite do BCrypt)
    @NotBlank(message = "Informe a nova senha")
    @Size(min = 8, max = 72, message = "A nova senha deve ter entre 8 e 72 caracteres")
    private String novaSenha;

    public String getSenhaAtual() { return senhaAtual; }
    public void setSenhaAtual(String senhaAtual) { this.senhaAtual = senhaAtual; }

    public String getNovaSenha() { return novaSenha; }
    public void setNovaSenha(String novaSenha) { this.novaSenha = novaSenha; }
}
