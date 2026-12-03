package com.nexsite.backend.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.sql.SQLException;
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

    // Recusa do banco como chega ao handler: o erro do Spring envolve o do PostgreSQL (com o código SQLState)
    private static DataIntegrityViolationException recusaDoBanco(String mensagemDoBanco, String sqlState) {
        return new DataIntegrityViolationException("could not execute statement",
                new SQLException(mensagemDoBanco, sqlState));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "CNPJ, banco em português | ERRO: duplicar valor da chave viola a restrição de unicidade \"empresas_cnpj_key\" Detalhe: Chave (cnpj)=(22.333.444/0001-81) já existe. | 409 | Este CNPJ já está cadastrado.",
            "CNPJ, banco em inglês    | ERROR: duplicate key value violates unique constraint \"empresas_cnpj_key\" Detail: Key (cnpj)=(22.333.444/0001-81) already exists. | 409 | Este CNPJ já está cadastrado.",
            "e-mail, banco em português | ERRO: duplicar valor da chave viola a restrição de unicidade \"usuarios_email_key\" Detalhe: Chave (email)=(a@b.com) já existe. | 409 | Este e-mail já está em uso.",
            "avaliação, banco em português | ERRO: duplicar valor da chave viola a restrição de unicidade \"uk_avaliacao\" Detalhe: Chave (empresa_id, autor_id)=(1, 2) já existe. | 409 | Você já avaliou esta empresa. Atualize a página e edite a sua avaliação."
    })
    @DisplayName("valor repetido é reconhecido pelo código 23505, em qualquer idioma do banco")
    void valorRepetidoEmQualquerIdioma(String caso, String mensagemDoBanco, int status, String erro) {
        var resposta = handler.handleIntegridade(recusaDoBanco(mensagemDoBanco, "23505"));

        assertThat(resposta.getStatusCode().value()).isEqualTo(status);
        assertThat(resposta.getBody()).isEqualTo(Map.of("erro", erro));
    }

    @Test
    @DisplayName("favoritar repetido (em português) continua sem erro: 204")
    void favoritoRepetidoEmPortugues() {
        var resposta = handler.handleIntegridade(recusaDoBanco(
                "ERRO: duplicar valor da chave viola a restrição de unicidade Detalhe: Chave (usuario_id, empresa_id)=(1, 2) já existe.", "23505"));

        assertThat(resposta.getStatusCode().value()).isEqualTo(204);
    }

    @Test
    @DisplayName("outra recusa do banco (coluna obrigatória vazia, 23502) continua 500 genérico")
    void outraRecusaContinua500() {
        var resposta = handler.handleIntegridade(recusaDoBanco(
                "ERRO: valor nulo na coluna \"nome\" da relação \"usuarios\" viola a restrição de não-nulo", "23502"));

        assertThat(resposta.getStatusCode().value()).isEqualTo(500);
        assertThat(resposta.getBody()).isEqualTo(Map.of("erro", "Erro ao salvar os dados. Tente novamente."));
    }
}
