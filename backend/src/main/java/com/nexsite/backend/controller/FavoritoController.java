package com.nexsite.backend.controller;

import com.nexsite.backend.dto.FavoritosDTO;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.FavoritoService;
import com.nexsite.backend.service.SessaoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Favoritos do usuário logado. Todos os pedidos exigem "Authorization: Bearer <token>". */
@RestController
@RequestMapping("/api/favoritos")
public class FavoritoController {

    private final FavoritoService favoritoService;
    private final SessaoService sessaoService;

    public FavoritoController(FavoritoService favoritoService, SessaoService sessaoService) {
        this.favoritoService = favoritoService;
        this.sessaoService = sessaoService;
    }

    /** Ids das empresas favoritas (o front pinta os corações com isso). */
    @GetMapping
    public FavoritosDTO listar(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        return new FavoritosDTO(favoritoService.ids(usuario));
    }

    @PutMapping("/{empresaId}")
    public ResponseEntity<Void> favoritar(@PathVariable Long empresaId,
                                          @RequestHeader(value = "Authorization", required = false) String authorization) {
        favoritoService.adicionar(sessaoService.exigirUsuario(authorization), empresaId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{empresaId}")
    public ResponseEntity<Void> desfavoritar(@PathVariable Long empresaId,
                                             @RequestHeader(value = "Authorization", required = false) String authorization) {
        favoritoService.remover(sessaoService.exigirUsuario(authorization), empresaId);
        return ResponseEntity.noContent().build();
    }
}
