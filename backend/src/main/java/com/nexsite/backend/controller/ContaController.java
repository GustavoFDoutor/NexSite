package com.nexsite.backend.controller;

import com.nexsite.backend.dto.InativarContaDTO;
import com.nexsite.backend.dto.TrocaEmailDTO;
import com.nexsite.backend.dto.TrocaNomeDTO;
import com.nexsite.backend.dto.TrocaSenhaDTO;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.ContaService;
import com.nexsite.backend.service.SessaoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Dados de acesso da conta logada (pessoa ou empresa). Exige "Authorization: Bearer (token)". */
@RestController
@RequestMapping("/api/conta")
public class ContaController {

    private final ContaService contaService;
    private final SessaoService sessaoService;

    public ContaController(ContaService contaService, SessaoService sessaoService) {
        this.contaService = contaService;
        this.sessaoService = sessaoService;
    }

    /** 204. As outras sessões da conta são encerradas; esta continua. */
    @PutMapping("/senha")
    public ResponseEntity<Void> trocarSenha(@RequestHeader(value = "Authorization", required = false) String authorization,
                                            @Valid @RequestBody TrocaSenhaDTO pedido, HttpServletRequest request) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        contaService.trocarSenha(usuario, SessaoService.extrairToken(authorization), pedido, request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /** 204. A conta fica inativa e todas as sessões dela acabam (inclusive esta). Entrar de novo reativa. */
    @PutMapping("/inativar")
    public ResponseEntity<Void> inativar(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @Valid @RequestBody InativarContaDTO pedido, HttpServletRequest request) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        contaService.inativar(usuario, pedido, request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /** CR-20: só conta de pessoa. Devolve {"nome": "..."} com o nome gravado (o site atualiza a sessão e o cabeçalho). */
    @PutMapping("/nome")
    public Map<String, String> trocarNome(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @Valid @RequestBody TrocaNomeDTO pedido) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        return Map.of("nome", contaService.trocarNome(usuario, pedido));
    }

    /** Devolve {"email": "..."} com o e-mail gravado. */
    @PutMapping("/email")
    public Map<String, String> trocarEmail(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @Valid @RequestBody TrocaEmailDTO pedido, HttpServletRequest request) {
        Usuario usuario = sessaoService.exigirUsuario(authorization);
        return Map.of("email", contaService.trocarEmail(usuario, pedido, request.getRemoteAddr()));
    }
}
