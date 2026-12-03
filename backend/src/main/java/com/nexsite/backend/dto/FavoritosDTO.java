package com.nexsite.backend.dto;

import java.util.List;

/** Ids das empresas favoritas do usuário logado. */
public record FavoritosDTO(List<Long> ids) {}
