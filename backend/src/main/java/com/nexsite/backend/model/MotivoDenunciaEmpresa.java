package com.nexsite.backend.model;

/** Por que alguém denunciou uma empresa. O nome (FOTO etc.) é o que fica no banco e trafega na API. */
public enum MotivoDenunciaEmpresa {
    FOTO("Foto ou logo impróprio"),
    NOME("Nome impróprio"),
    CATEGORIA("Categoria ou tipo errado"),
    INFORMACOES("Informações falsas ou enganosas"),
    GOLPE("Golpe ou fraude"),
    OUTRO("Outro");

    private final String rotulo;

    MotivoDenunciaEmpresa(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
