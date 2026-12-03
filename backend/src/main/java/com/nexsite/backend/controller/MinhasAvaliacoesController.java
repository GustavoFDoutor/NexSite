package com.nexsite.backend.controller;

import com.nexsite.backend.dto.MinhaAvaliacaoDTO;
import com.nexsite.backend.dto.PaginaDTO;
import com.nexsite.backend.service.AvaliacaoService;
import com.nexsite.backend.service.SessaoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Avaliações feitas pela pessoa logada (página "Minha conta"). Exige "Authorization: Bearer <token>". */
@RestController
@RequestMapping("/api/avaliacoes")
public class MinhasAvaliacoesController {

    private final AvaliacaoService avaliacaoService;
    private final SessaoService sessaoService;

    public MinhasAvaliacoesController(AvaliacaoService avaliacaoService, SessaoService sessaoService) {
        this.avaliacaoService = avaliacaoService;
        this.sessaoService = sessaoService;
    }

    /** 401 sem login; 403 para conta de empresa. Da mais nova para a mais antiga. */
    @GetMapping("/minhas")
    public PaginaDTO<MinhaAvaliacaoDTO> minhas(@RequestHeader(value = "Authorization", required = false) String authorization,
                                               @RequestParam(defaultValue = "0") int pagina,
                                               @RequestParam(defaultValue = "5") int tamanho) {
        return avaliacaoService.minhas(sessaoService.exigirUsuario(authorization), pagina, tamanho);
    }
}
