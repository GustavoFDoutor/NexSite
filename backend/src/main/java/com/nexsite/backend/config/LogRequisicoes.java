package com.nexsite.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Observabilidade: uma linha de log para cada pedido à API, com método, caminho, código de resposta e tempo.
 * Exemplo: "GET /api/empresas 200 35ms". No Render, essas linhas aparecem em Logs.
 *
 * Fica de fora o que poderia ter dado pessoal: a parte depois do "?" (buscas, e-mails no painel do admin),
 * o corpo do pedido e o cabeçalho Authorization (o token). O /actuator/health também fica de fora,
 * porque o Render chama ele a cada poucos segundos e encheria o log.
 * Pedido que demora mais de 2 segundos sai como aviso (WARN), para achar lentidão.
 */
@Component
public class LogRequisicoes extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("nexsite.requisicoes");
    static final long LENTO_MS = 2000;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return pedido.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        long inicio = System.nanoTime();
        try {
            cadeia.doFilter(pedido, resposta);
        } finally {
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            String linha = pedido.getMethod() + " " + pedido.getRequestURI() + " " + resposta.getStatus() + " " + ms + "ms";
            if (ms > LENTO_MS) {
                log.warn("{} (lento)", linha);
            } else {
                log.info(linha);
            }
        }
    }
}
