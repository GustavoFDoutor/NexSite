package com.nexsite.backend.dto;

import java.util.List;

/** Logo e galeria da empresa logada (só os ids; as imagens ficam em GET /api/fotos/{id}). */
public record MinhasFotosDTO(
        Long logoId,      // null = sem logo
        List<Long> fotos, // galeria, na ordem em que foram enviadas
        int maxFotos      // limite da galeria (6)
) {}
