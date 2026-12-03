package com.nexsite.backend.model;

/**
 * Plano do anúncio. O valor (GRATUITO / NORMAL / PATROCINADO) é o que fica no banco e trafega na API.
 *  - GRATUITO: toda empresa nova começa nele; vale por um período (nexsite.plano.gratis-dias). Depois, o anúncio sai do site
 *    até a empresa escolher outro plano.
 *  - NORMAL: o anúncio aparece normalmente, sem prazo.
 *  - PATROCINADO: aparece no topo da busca (menos em "Mais bem avaliadas") e tem prioridade nos destaques da home.
 * Por enquanto não há pagamento: a própria empresa escolhe o plano na página "Minha empresa".
 */
public enum Plano {
    GRATUITO("Gratuito"),
    NORMAL("Normal"),
    PATROCINADO("Patrocinado");

    private final String rotulo;

    Plano(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
