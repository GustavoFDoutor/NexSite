package com.nexsite.backend.model;

/**
 * Tipo de conta. O valor (USUARIO / EMPRESA / ADMIN) é o que trafega entre front e back
 * e o que fica salvo no banco, independente do texto exibido na tela.
 * ADMIN não pode ser escolhido no cadastro: a conta de administrador é criada pelo .env (ADMIN_EMAIL / ADMIN_SENHA).
 */
public enum TipoPerfil {
    USUARIO,
    EMPRESA,
    ADMIN
}
