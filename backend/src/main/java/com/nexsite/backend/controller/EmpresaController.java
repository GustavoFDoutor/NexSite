package com.nexsite.backend.controller;

import com.nexsite.backend.dto.*;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.service.EmpresaEdicaoService;
import com.nexsite.backend.service.EmpresaService;
import com.nexsite.backend.service.SessaoService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/** Consulta pública de empresas (não exige login). */
@RestController
@RequestMapping("/api/empresas")
public class EmpresaController {

    private final EmpresaService empresaService;
    private final SessaoService sessaoService;
    private final EmpresaEdicaoService edicaoService;

    public EmpresaController(EmpresaService empresaService, SessaoService sessaoService, EmpresaEdicaoService edicaoService) {
        this.empresaService = empresaService;
        this.sessaoService = sessaoService;
        this.edicaoService = edicaoService;
    }

    /**
     * Exemplo: GET /api/empresas?categorias=TECNOLOGIA,MARKETING&tipos=LOJA&estado=GO&cidade=Goiânia
     *                           &precoMin=100&precoMax=500&notaMin=4&q=padaria&ordem=nome&pagina=0&tamanho=10
     * "favoritas": true devolve só as favoritas do usuário logado (envie o token em Authorization).
     * "notaMin": só empresas com média de avaliações igual ou maior (ex.: 4 ou 4.5). Quem não tem avaliações fica de fora.
     * Todos os parâmetros são opcionais. "ordem": recentes (padrão), melhores (nota ponderada pela quantidade de avaliações), destaques (o mesmo ranking com as patrocinadas primeiro), nome ou preco. Fora de "melhores", as patrocinadas vêm primeiro.
     */
    @GetMapping
    public PaginaDTO<EmpresaResumoDTO> listar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<Categoria> categorias,
            @RequestParam(required = false) List<TipoEmpresa> tipos,
            @RequestParam(required = false) Estado estado,
            @RequestParam(required = false) String cidade,
            @RequestParam(required = false) BigDecimal precoMin,
            @RequestParam(required = false) BigDecimal precoMax,
            @RequestParam(required = false) BigDecimal notaMin,
            @RequestParam(defaultValue = "false") boolean favoritas,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "recentes") String ordem,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "10") int tamanho) {

        // favoritas=true: só as empresas que o usuário logado favoritou (exige login)
        Long favoritosDe = favoritas ? sessaoService.exigirUsuario(authorization).getId() : null;

        FiltroEmpresa filtro = new FiltroEmpresa(q, categorias, tipos, estado, cidade, precoMin, precoMax, notaMin, favoritosDe);
        return empresaService.buscar(filtro, ordem, pagina, tamanho);
    }

    /**
     * A empresa do usuário logado, para preencher o formulário de edição. Exige login de conta de EMPRESA.
     * Sem id na URL de propósito: a empresa vem do token, então ninguém consegue ver/editar a de outra conta.
     */
    @GetMapping("/minha")
    public MinhaEmpresaDTO minha(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return edicaoService.minha(sessaoService.exigirUsuario(authorization));
    }

    /** Atualiza o anúncio da empresa do usuário logado (substitui todos os campos editáveis). */
    @PutMapping("/minha")
    public MinhaEmpresaDTO atualizarMinha(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @Valid @RequestBody EmpresaEdicaoDTO pedido) {
        return edicaoService.atualizar(sessaoService.exigirUsuario(authorization), pedido);
    }

    /** Troca o plano da empresa do usuário logado: {"plano": "NORMAL"} ou {"plano": "PATROCINADO"}. */
    @PutMapping("/minha/plano")
    public MinhaEmpresaDTO trocarPlano(@RequestHeader(value = "Authorization", required = false) String authorization,
                                       @Valid @RequestBody PlanoDTO pedido) {
        return edicaoService.trocarPlano(sessaoService.exigirUsuario(authorization), pedido.getPlano());
    }

    /** Perfil completo de uma empresa. Responde 404 se o id não existir ou se ela estiver fora do site. */
    @GetMapping("/{id}")
    public EmpresaPerfilDTO perfil(@PathVariable Long id) {
        return empresaService.buscarPorId(id);
    }

    /** Totais por categoria (página inicial). */
    @GetMapping("/resumo")
    public ResumoDTO resumo() {
        return empresaService.resumo();
    }

    /** Listas de categorias e tipos, para o front montar filtros e formulário sem repetir os valores. */
    @GetMapping("/opcoes")
    public OpcoesDTO opcoes() {
        return empresaService.opcoes();
    }
}
