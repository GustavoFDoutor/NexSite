package com.nexsite.backend.controller;

import com.nexsite.backend.dto.MinhasFotosDTO;
import com.nexsite.backend.model.FotoEmpresa;
import com.nexsite.backend.service.FotoService;
import com.nexsite.backend.service.SessaoService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

/**
 * Fotos das empresas.
 *  - Público: GET /api/fotos/{id} entrega a imagem (404 se a empresa estiver fora do site).
 *  - Empresa logada: logo e galeria em /api/empresas/minha/... (o arquivo vai no campo "arquivo", multipart/form-data).
 */
@RestController
@RequestMapping("/api")
public class FotoController {

    private final FotoService fotoService;
    private final SessaoService sessaoService;

    public FotoController(FotoService fotoService, SessaoService sessaoService) {
        this.fotoService = fotoService;
        this.sessaoService = sessaoService;
    }

    @GetMapping("/fotos/{id}")
    public ResponseEntity<byte[]> imagem(@PathVariable Long id) {
        return fotoService.publica(id)
                .map(FotoController::resposta)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private static ResponseEntity<byte[]> resposta(FotoEmpresa f) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.getContentType()))
                // trocar a foto gera outro id, então dá para guardar em cache; 1 hora para uma foto removida sumir logo
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")                   // o navegador não "adivinha" outro tipo
                .header("Content-Security-Policy", "default-src 'none'; sandbox") // aberta sozinha, não roda nada
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(f.getConteudo());
    }

    @GetMapping("/empresas/minha/fotos")
    public MinhasFotosDTO minhas(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return fotoService.minhas(sessaoService.exigirUsuario(authorization));
    }

    @PutMapping(value = "/empresas/minha/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MinhasFotosDTO enviarLogo(@RequestHeader(value = "Authorization", required = false) String authorization,
                                     @RequestParam("arquivo") MultipartFile arquivo) {
        return fotoService.enviarLogo(sessaoService.exigirUsuario(authorization), arquivo);
    }

    @DeleteMapping("/empresas/minha/logo")
    public MinhasFotosDTO removerLogo(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return fotoService.removerLogo(sessaoService.exigirUsuario(authorization));
    }

    @PostMapping(value = "/empresas/minha/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MinhasFotosDTO adicionarFoto(@RequestHeader(value = "Authorization", required = false) String authorization,
                                        @RequestParam("arquivo") MultipartFile arquivo) {
        return fotoService.adicionarFoto(sessaoService.exigirUsuario(authorization), arquivo);
    }

    @DeleteMapping("/empresas/minha/fotos/{fotoId}")
    public MinhasFotosDTO removerFoto(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @PathVariable Long fotoId) {
        return fotoService.removerFoto(sessaoService.exigirUsuario(authorization), fotoId);
    }
}
