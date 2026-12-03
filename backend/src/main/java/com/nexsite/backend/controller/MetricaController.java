package com.nexsite.backend.controller;

import com.nexsite.backend.dto.DesempenhoDTO;
import com.nexsite.backend.model.TipoEvento;
import com.nexsite.backend.service.MetricaService;
import com.nexsite.backend.service.SessaoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Painel de desempenho das empresas.
 *  - Público: POST /api/empresas/{id}/eventos com {"tipo":"VISITA"} (ou SITE, WHATSAPP, LIGAR). Sempre 204.
 *    O login é opcional: se vier, serve só para não contar a própria empresa nem o admin.
 *  - Empresa logada: GET /api/empresas/minha/desempenho?dias=30 (ou 7).
 */
@RestController
@RequestMapping("/api")
public class MetricaController {

    public record EventoDTO(TipoEvento tipo) {}

    private final MetricaService metricaService;
    private final SessaoService sessaoService;

    public MetricaController(MetricaService metricaService, SessaoService sessaoService) {
        this.metricaService = metricaService;
        this.sessaoService = sessaoService;
    }

    @PostMapping("/empresas/{id}/eventos")
    public ResponseEntity<Void> registrar(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @PathVariable Long id, @RequestBody EventoDTO evento, HttpServletRequest request) {
        var logado = sessaoService.usuarioDoToken(SessaoService.extrairToken(authorization)).orElse(null);
        metricaService.registrar(id, evento.tipo(), logado, request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/empresas/minha/desempenho")
    public DesempenhoDTO desempenho(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestParam(defaultValue = "30") int dias) {
        return metricaService.desempenho(sessaoService.exigirUsuario(authorization), dias);
    }
}
