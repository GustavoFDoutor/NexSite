package com.nexsite.backend.util;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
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
        String primeiro = maiusculaNoInicio(partes[0]); // "carla mendes" (cadastrado antes do ajuste) aparece "Carla M."
        if (partes.length == 1) return primeiro;
        String ultimo = partes[partes.length - 1];
        return primeiro + " " + ultimo.substring(0, ultimo.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT) + ".";
    }

    // Ligações que ficam em minúsculas no meio do nome ("Maria da Silva", "João e Souza"); no começo e no fim, maiúsculas
    private static final Set<String> LIGACOES = Set.of("de", "da", "do", "das", "dos", "e", "di", "du", "del");
    private static final Pattern INICIO_DE_PARTE = Pattern.compile("(^|[-'’])(\\p{L})");

    /**
     * Nome digitado todo em minúsculas ganha as iniciais maiúsculas: "maria da silva" -> "Maria da Silva",
     * "ana-clara d'ávila" -> "Ana-Clara D'Ávila". Se já tem alguma maiúscula, fica como a pessoa escreveu
     * ("McDonald", "DiCaprio"). Espera o nome já limpo (ver limpar).
     */
    public static String capitalizar(String nome) {
        // Locale.ROOT: o resultado não depende do idioma do servidor (em turco, "i" viraria "İ")
        if (nome == null || nome.isEmpty() || !nome.equals(nome.toLowerCase(Locale.ROOT))) return nome;
        String[] palavras = nome.split(" ");
        for (int i = 0; i < palavras.length; i++) {
            boolean noMeio = i > 0 && i < palavras.length - 1;
            if (noMeio && LIGACOES.contains(palavras[i])) continue;
            // quoteReplacement por garantia: o texto trocado nunca é lido como comando da troca (ex.: "$1")
            palavras[i] = INICIO_DE_PARTE.matcher(palavras[i])
                    .replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2).toUpperCase(Locale.ROOT)));
        }
        return String.join(" ", palavras);
    }

    private static String maiusculaNoInicio(String palavra) {
        if (palavra.isEmpty()) return palavra;
        int fim = palavra.offsetByCodePoints(0, 1);
        return palavra.substring(0, fim).toUpperCase(Locale.ROOT) + palavra.substring(fim);
    }
}
