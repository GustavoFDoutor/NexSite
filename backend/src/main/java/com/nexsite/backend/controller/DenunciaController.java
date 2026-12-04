package com.nexsite.backend.controller;

import com.nexsite.backend.dto.DenunciaEmpresaRequestDTO;
import com.nexsite.backend.dto.DenunciaRequestDTO;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.DenunciaService;
import com.nexsite.backend.service.SessaoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Denúncias de avaliações e de empresas. Exigem login (pessoa ou empresa); 204 quando a denúncia foi registrada. */
@RestController
@RequestMapping("/api")
public class DenunciaController {

    private final DenunciaService denunciaService;
    private final SessaoService sessaoService;

    public DenunciaController(DenunciaService denunciaService, SessaoService sessaoService) {
        this.denunciaService = denunciaService;
        this.sessaoService = sessaoService;
    }

    @PostMapping("/avaliacoes/{avaliacaoId}/denuncias")
    public ResponseEntity<Void> denunciarAvaliacao(@PathVariable Long avaliacaoId,
                                                   @RequestHeader(value = "Authorization", required = false) String authorization,
                                                   @Valid @RequestBody DenunciaRequestDTO pedido) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        denunciaService.denunciar(avaliacaoId, usuario, pedido);
        return ResponseEntity.noContent().build();
    }

    /** CR-19: ids das avaliações desta empresa que a conta logada já denunciou (lista vazia se nenhuma). */
    @GetMapping("/empresas/{empresaId}/avaliacoes/denunciadas-por-mim")
    public List<Long> avaliacoesDenunciadas(@PathVariable Long empresaId,
                                            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        return denunciaService.avaliacoesDenunciadasPor(empresaId, usuario);
    }

    @PostMapping("/empresas/{empresaId}/denuncias")
    public ResponseEntity<Void> denunciarEmpresa(@PathVariable Long empresaId,
                                                 @RequestHeader(value = "Authorization", required = false) String authorization,
                                                 @Valid @RequestBody DenunciaEmpresaRequestDTO pedido) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        denunciaService.denunciarEmpresa(empresaId, usuario, pedido);
        return ResponseEntity.noContent().build();
    }
}
