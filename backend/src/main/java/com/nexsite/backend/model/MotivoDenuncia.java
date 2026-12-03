package com.nexsite.backend.model;

/** Por que alguém denunciou uma avaliação. O nome (OFENSIVA etc.) é o que fica no banco e trafega na API. */
public enum MotivoDenuncia {
    OFENSIVA("Ofensiva"),
    SPAM("Spam ou propaganda"),
    FALSA("Falsa ou enganosa"),
    OUTRO("Outro");

    private final String rotulo;

    MotivoDenuncia(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
