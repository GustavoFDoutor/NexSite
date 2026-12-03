package com.nexsite.backend.integracao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Observabilidade pela rede de verdade (servidor numa porta aleatória):
 * o endereço de saúde e a linha de log de cada pedido.
 */
@DisplayName("Integração: observabilidade (saúde e log dos pedidos)")
@ExtendWith(OutputCaptureExtension.class)
class ObservabilidadeTest extends TesteComBanco {

    @Autowired
    private Environment ambiente;

    private final HttpClient http = HttpClient.newHttpClient();
    private String servidor;

    @BeforeEach
    void endereco() {
        servidor = "http://localhost:" + ambiente.getProperty("local.server.port");
    }

    private HttpResponse<String> get(String caminho) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(servidor + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("/actuator/health responde UP, sem mostrar detalhes do banco")
    void saudeResponde() throws Exception {
        HttpResponse<String> r = get("/actuator/health");

        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("\"status\":\"UP\"");
        // sem detalhes: nada de "components", nome do banco ou espaço em disco
        assertThat(r.body()).doesNotContain("components", "PostgreSQL", "diskSpace", "nexsite_test");
    }

    @Test
    @DisplayName("os outros endpoints do Actuator (variáveis, beans...) ficam fechados")
    void outrosEndpointsFechados() throws Exception {
        for (String caminho : new String[]{"/actuator/env", "/actuator/beans", "/actuator/configprops", "/actuator/heapdump"}) {
            assertThat(get(caminho).statusCode()).as(caminho).isEqualTo(404);
        }
    }

    @Test
    @DisplayName("cada pedido gera uma linha de log com método, caminho, código e tempo, sem o que vem depois do ?")
    void linhaDeLogPorPedido(CapturedOutput saida) throws Exception {
        get("/api/empresas?q=segredo@exemplo.com");
        get("/api/empresas/999999");
        get("/actuator/health");

        assertThat(saida.getOut()).containsPattern("GET /api/empresas 200 \\d+ms");
        assertThat(saida.getOut()).containsPattern("GET /api/empresas/999999 404 \\d+ms");
        assertThat(saida.getOut()).doesNotContain("segredo@exemplo.com");
        assertThat(saida.getOut()).doesNotContain("GET /actuator/health");
    }
}
