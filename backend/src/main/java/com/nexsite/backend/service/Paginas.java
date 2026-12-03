package com.nexsite.backend.service;

import com.nexsite.backend.exception.RegraNegocioException;

/** Regra comum de paginação das listagens (empresas e avaliações). */
final class Paginas {

    private Paginas() {}

    /**
     * O banco pula "pagina x tamanho" registros. Esse número precisa caber num int,
     * senão o Spring lança erro e a API respondia 500 (ex.: ?pagina=50000000&tamanho=50).
     * Nenhuma página real chega perto desse limite, então um valor assim é tratado como página inválida (400).
     */
    static void exigirDeslocamentoValido(int pagina, int tamanho) {
        if ((long) pagina * tamanho > Integer.MAX_VALUE) {
            throw new RegraNegocioException("Página inválida.");
        }
    }
}
