package com.nexsite.backend.util;

/**
 * Gera CNPJs numéricos VÁLIDOS (com máscara) para os testes de integração e de sistema.
 * Cada número n gera um CNPJ diferente: 0000000n/0001-DV.
 */
public final class CnpjsDeTeste {

    private CnpjsDeTeste() {}

    public static String gerar(int n) {
        String base = String.format("%08d", n) + "0001";
        int dv1 = digito(base, new int[]{5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2});
        int dv2 = digito(base + dv1, new int[]{6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2});
        String c = base + dv1 + dv2;
        return c.substring(0, 2) + "." + c.substring(2, 5) + "." + c.substring(5, 8) + "/" + c.substring(8, 12) + "-" + c.substring(12);
    }

    private static int digito(String numeros, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (numeros.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
