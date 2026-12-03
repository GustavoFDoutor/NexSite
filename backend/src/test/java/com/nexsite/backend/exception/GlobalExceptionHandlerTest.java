package com.nexsite.backend.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário da resposta de erros inesperados: sempre {"erro": ...}, sem detalhe técnico. */
@DisplayName("Unitário: GlobalExceptionHandler (erros inesperados)")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("erro desconhecido vira 500 com mensagem genérica, sem a mensagem interna")
    void erroDesconhecido() {
        var resposta = handler.handleInesperado(new IllegalStateException("senha=123 em com.nexsite.Algo"));

        assertThat(resposta.getStatusCode().value()).isEqualTo(500);
        assertThat(resposta.getBody()).isEqualTo(Map.of("erro", "Erro interno. Tente novamente."));
    }

    @Test
    @DisplayName("erro do Spring mantém o código HTTP (405) e o cabeçalho Allow")
    void metodoNaoPermitido() {
        var resposta = handler.handleInesperado(new HttpRequestMethodNotSupportedException("DELETE", List.of("GET")));

        assertThat(resposta.getStatusCode().value()).isEqualTo(405);
        assertThat(resposta.getHeaders().getFirst(HttpHeaders.ALLOW)).isEqualTo("GET");
        assertThat(resposta.getBody()).isEqualTo(Map.of("erro", "Método não permitido neste endereço."));
    }

    @Test
    @DisplayName("parâmetro obrigatório faltando continua 400")
    void parametroFaltando() {
        var resposta = handler.handleInesperado(new MissingServletRequestParameterException("pagina", "int"));

        assertThat(resposta.getStatusCode().value()).isEqualTo(400);
        assertThat(resposta.getBody()).containsKey("erro");
    }
}
