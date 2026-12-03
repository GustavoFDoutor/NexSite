package com.nexsite.backend.util;

import com.nexsite.backend.model.Estado;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Lista oficial dos municípios de cada estado (arquivo municipios-ibge.csv, tirado da API do IBGE).
 * O site usa a mesma lista ao vivo; quando o IBGE está fora do ar a cidade vira texto livre,
 * por isso a API confere aqui de novo e grava sempre o nome oficial ("goiania" vira "Goiânia").
 */
public final class Municipios {

    private static final String ARQUIVO = "/municipios-ibge.csv";

    /** estado -> (nome sem acento, minúsculo) -> nome oficial */
    private static final Map<Estado, Map<String, String>> POR_ESTADO = carregar();

    private Municipios() {}

    /** O nome oficial da cidade, se ela existe no estado. Ignora maiúsculas, acentos e espaços repetidos. */
    public static Optional<String> nomeOficial(Estado estado, String cidade) {
        if (estado == null || cidade == null) return Optional.empty();
        return Optional.ofNullable(POR_ESTADO.getOrDefault(estado, Map.of()).get(chave(cidade)));
    }

    static int total() {
        return POR_ESTADO.values().stream().mapToInt(Map::size).sum();
    }

    private static String chave(String nome) {
        return Normalizer.normalize(nome.trim().replaceAll("\\s+", " "), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private static Map<Estado, Map<String, String>> carregar() {
        Map<Estado, Map<String, String>> mapa = new EnumMap<>(Estado.class);
        try (InputStream in = Municipios.class.getResourceAsStream(ARQUIVO)) {
            if (in == null) throw new IllegalStateException("Arquivo " + ARQUIVO + " não encontrado.");
            BufferedReader leitor = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String linha;
            while ((linha = leitor.readLine()) != null) {
                if (linha.isBlank() || linha.startsWith("#")) continue;
                int sep = linha.indexOf(';');
                Estado uf = Estado.valueOf(linha.substring(0, sep));
                String nome = linha.substring(sep + 1).trim();
                mapa.computeIfAbsent(uf, k -> new HashMap<>()).put(chave(nome), nome);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        mapa.replaceAll((uf, cidades) -> Collections.unmodifiableMap(cidades));
        return Collections.unmodifiableMap(mapa);
    }
}
