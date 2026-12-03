package com.nexsite.backend.controller;

import com.nexsite.backend.dto.AdminDTO;
import com.nexsite.backend.dto.AdminPedidos;
import com.nexsite.backend.dto.PaginaDTO;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.AdminService;
import com.nexsite.backend.service.FotoService;
import org.springframework.http.ResponseEntity;
import com.nexsite.backend.service.SessaoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Área do administrador. Todas as rotas exigem "Authorization: Bearer (token)" de uma conta ADMIN:
 * sem login = 401; logado sem ser admin = 403.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final SessaoService sessaoService;
    private final FotoService fotoService;

    public AdminController(AdminService adminService, SessaoService sessaoService, FotoService fotoService) {
        this.adminService = adminService;
        this.sessaoService = sessaoService;
        this.fotoService = fotoService;
    }

    @GetMapping("/resumo")
    public AdminDTO.Resumo resumo(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return adminService.resumo(admin(authorization));
    }

    /** ?q= busca por nome, e-mail ou CNPJ. 20 por página. */
    @GetMapping("/empresas")
    public PaginaDTO<AdminDTO.EmpresaAdmin> empresas(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                     @RequestParam(defaultValue = "") String q,
                                                     @RequestParam(defaultValue = "0") int pagina) {
        return adminService.empresas(admin(authorization), q, pagina);
    }

    @PutMapping("/empresas/{empresaId}/plano")
    public AdminDTO.EmpresaAdmin trocarPlano(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @PathVariable Long empresaId,
                                             @Valid @RequestBody AdminPedidos.TrocaPlano pedido) {
        return adminService.trocarPlano(admin(authorization), empresaId, pedido.getPlano(), pedido.getDiasGratis());
    }

    /** Encerra agora o período grátis da empresa (o anúncio sai do site até ela escolher um plano). */
    @PutMapping("/empresas/{empresaId}/encerrar-gratis")
    public AdminDTO.EmpresaAdmin encerrarGratis(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                @PathVariable Long empresaId) {
        return adminService.encerrarGratis(admin(authorization), empresaId);
    }

    /** ?q= busca por nome ou e-mail. Só contas de pessoa (as de empresa estão em /empresas). */
    @GetMapping("/pessoas")
    public PaginaDTO<AdminDTO.PessoaAdmin> pessoas(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                   @RequestParam(defaultValue = "") String q,
                                                   @RequestParam(defaultValue = "0") int pagina) {
        return adminService.pessoas(admin(authorization), q, pagina);
    }

    /** Suspende ou reativa uma conta (pessoa ou empresa). Devolve {"situacao": "SUSPENSA" | "ATIVA"}. */
    @PutMapping("/contas/{usuarioId}/suspensa")
    public Map<String, String> suspender(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable Long usuarioId,
                                         @Valid @RequestBody AdminPedidos.Suspensao pedido) {
        return Map.of("situacao", adminService.suspender(admin(authorization), usuarioId, pedido.getSuspensa()));
    }

    /** As avaliações mais recentes, inclusive as ocultas (?ocultas=true mostra só elas). */
    @GetMapping("/avaliacoes")
    public PaginaDTO<AdminDTO.AvaliacaoAdmin> avaliacoes(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                         @RequestParam(defaultValue = "false") boolean ocultas,
                                                         @RequestParam(defaultValue = "0") int pagina) {
        return adminService.avaliacoes(admin(authorization), ocultas, pagina);
    }

    /** Avaliações com denúncias esperando decisão. */
    @GetMapping("/denuncias")
    public PaginaDTO<AdminDTO.AvaliacaoDenunciada> denuncias(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                             @RequestParam(defaultValue = "0") int pagina) {
        return adminService.denuncias(admin(authorization), pagina);
    }

    /** Oculta ou mostra de novo. Também resolve as denúncias pendentes da avaliação. */
    @PutMapping("/avaliacoes/{avaliacaoId}/oculta")
    public AdminDTO.AvaliacaoAdmin ocultar(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @PathVariable Long avaliacaoId,
                                           @Valid @RequestBody AdminPedidos.Ocultacao pedido) {
        return adminService.ocultar(admin(authorization), avaliacaoId, pedido.getOculta());
    }

    /** Empresas com denúncias esperando decisão (com logo, fotos e as denúncias). */
    @GetMapping("/denuncias-empresas")
    public PaginaDTO<AdminDTO.EmpresaDenunciada> denunciasEmpresas(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                                    @RequestParam(defaultValue = "0") int pagina) {
        return adminService.denunciasEmpresas(admin(authorization), pagina);
    }

    /** Encerra as denúncias pendentes da empresa sem mudar nada nela. Devolve {"encerradas": n}. */
    @PutMapping("/empresas/{empresaId}/denuncias/encerrar")
    public Map<String, Integer> encerrarDenunciasEmpresa(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                         @PathVariable Long empresaId) {
        return Map.of("encerradas", adminService.encerrarDenunciasEmpresa(admin(authorization), empresaId));
    }

    /** Remove um logo ou uma foto imprópria de qualquer empresa. 204. */
    @DeleteMapping("/fotos/{fotoId}")
    public ResponseEntity<Void> removerFoto(@RequestHeader(value = "Authorization", required = false) String authorization,
                                            @PathVariable Long fotoId) {
        fotoService.removerPeloAdmin(admin(authorization), fotoId);
        return ResponseEntity.noContent().build();
    }

    private Usuario admin(String authorization) {
        Usuario usuario = sessaoService.exigirUsuario(authorization); // 401
        AdminService.exigirAdmin(usuario);                            // 403
        return usuario;
    }
}
