package com.nexsite.backend.util;

import java.util.Arrays;
import java.util.regex.Pattern;

public final class NomeUtil {

    private NomeUtil() {}

    // Cada palavra começa com letra e pode ter letras, apóstrofo, hífen ou ponto (ex.: D'Ávila, Ana-Clara, Jr.)
    private static final Pattern PALAVRA = Pattern.compile("\\p{L}[\\p{L}'’.\\-]*");

    /** Tira os espaços das pontas e junta espaços repetidos: "  Maria   da Silva " -> "Maria da Silva". */
    public static String limpar(String nome) {
        return nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
    }

    /** O nome só tem letras (e ' - . dentro das palavras). Números e símbolos como "!!!" ficam de fora. */
    public static boolean temSoLetras(String nome) {
        String limpo = limpar(nome);
        return !limpo.isEmpty() && Arrays.stream(limpo.split(" ")).allMatch(p -> PALAVRA.matcher(p).matches());
    }

    /** Nome e sobrenome: pelo menos duas palavras com 2 letras ou mais ("Ana Souza" sim; "Ana" ou "Ana S." não). */
    public static boolean ehNomeCompleto(String nome) {
        return Arrays.stream(limpar(nome).split(" "))
                .filter(p -> p.codePoints().filter(Character::isLetter).count() >= 2)
                .count() >= 2;
    }

    /** "Maria da Silva" -> "Maria S."; "Maria" -> "Maria". Evita expor o nome completo de quem avalia. */
    public static String abreviar(String nome) {
        if (nome == null || nome.isBlank()) return "Usuário";
        String[] partes = nome.trim().split("\\s+");
        if (partes.length == 1) return partes[0];
        String ultimo = partes[partes.length - 1];
        return partes[0] + " " + ultimo.substring(0, ultimo.offsetByCodePoints(0, 1)).toUpperCase() + ".";
    }
}
