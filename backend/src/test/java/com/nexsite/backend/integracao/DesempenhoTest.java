package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.MetricaService;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Painel de desempenho: contagem de visitas/cliques e o GET /api/empresas/minha/desempenho. */
@DisplayName("Integração: painel de desempenho da empresa")
class DesempenhoTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private WebApplicationContext contexto;
    @Autowired private SessaoService sessaoService;

    private MockMvc mvc;

    @BeforeEach
    void prepararMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    private record Resposta(int status, JsonNode corpo) {}

    private Resposta chamar(MockHttpServletRequestBuilder pedido) throws Exception {
        MockHttpServletResponse r = mvc.perform(pedido).andReturn().getResponse();
        String texto = r.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto));
    }

    /** IP novo a cada chamada desta função: a lista "já contado hoje" fica na memória entre os testes. */
    private static String ipNovo() {
        return "10.9." + (proximo() % 250) + "." + (proximo() % 250);
    }

    private Resposta evento(Empresa empresa, String tipo, String ip, String token) throws Exception {
        MockHttpServletRequestBuilder p = post("/api/empresas/" + empresa.getId() + "/eventos")
                .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\":\"" + tipo + "\"}")
                .with(r -> { r.setRemoteAddr(ip); return r; });
        if (token != null) p.header("Authorization", "Bearer " + token);
        return chamar(p);
    }

    private JsonNode desempenho(Empresa empresa, int dias) throws Exception {
        Resposta r = chamar(get("/api/empresas/minha/desempenho?dias=" + dias)
                .header("Authorization", "Bearer " + sessaoService.criar(empresa.getResponsavel())));
        assertThat(r.status()).isEqualTo(200);
        return r.corpo();
    }

    @Test
    @DisplayName("conta visita e cliques; o mesmo IP conta uma vez por dia em cada item")
    void contaUmaVezPorDia() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        String ip1 = ipNovo(), ip2 = ipNovo();

        for (int i = 0; i < 3; i++) assertThat(evento(loja, "VISITA", ip1, null).status()).isEqualTo(204);
        evento(loja, "VISITA", ip2, null);
        evento(loja, "WHATSAPP", ip1, null);
        evento(loja, "WHATSAPP", ip1, null);
        evento(loja, "SITE", ip1, null);
        evento(loja, "LIGAR", ip2, null);

        JsonNode atual = desempenho(loja, 7).get("atual");
        assertThat(atual.get("visitas").asInt()).isEqualTo(2);
        assertThat(atual.get("whatsapp").asInt()).isEqualTo(1);
        assertThat(atual.get("site").asInt()).isEqualTo(1);
        assertThat(atual.get("ligar").asInt()).isEqualTo(1);
        assertThat(atual.get("cliques").asInt()).isEqualTo(3);
    }

    @Test
    @DisplayName("a própria empresa e o admin não contam; outra pessoa logada conta")
    void donoEAdminNaoContam() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Usuario admin = usuarios.save(new Usuario("Administrador", "admin@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.ADMIN));
        Usuario maria = criarPessoa("Maria Souza");

        assertThat(evento(loja, "VISITA", ipNovo(), sessaoService.criar(loja.getResponsavel())).status()).isEqualTo(204);
        assertThat(evento(loja, "VISITA", ipNovo(), sessaoService.criar(admin)).status()).isEqualTo(204);
        evento(loja, "VISITA", ipNovo(), sessaoService.criar(maria));
        evento(loja, "VISITA", ipNovo(), "token-que-nao-existe"); // token inválido = visitante comum

        assertThat(desempenho(loja, 7).get("atual").get("visitas").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("evento: empresa inexistente dá 404, tipo errado ou vazio dá 400")
    void eventoRecusado() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Empresa fantasma = criarEmpresa("Fantasma");
        empresas.deleteById(fantasma.getId());

        assertThat(evento(fantasma, "VISITA", ipNovo(), null).status()).isEqualTo(404);
        assertThat(evento(loja, "CURTIDA", ipNovo(), null).status()).isEqualTo(400);
        assertThat(chamar(post("/api/empresas/" + loja.getId() + "/eventos")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("painel: sem login 401, pessoa 403, período fora de 7/30 dá 400")
    void painelPermissoes() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Usuario maria = criarPessoa("Maria Souza");

        assertThat(chamar(get("/api/empresas/minha/desempenho")).status()).isEqualTo(401);
        assertThat(chamar(get("/api/empresas/minha/desempenho")
                .header("Authorization", "Bearer " + sessaoService.criar(maria))).status()).isEqualTo(403);
        assertThat(chamar(get("/api/empresas/minha/desempenho?dias=90")
                .header("Authorization", "Bearer " + sessaoService.criar(loja.getResponsavel()))).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("painel: lista todos os dias (com zero nos vazios) e separa o período anterior; não mistura empresas")
    void periodos() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Empresa outra = criarEmpresa("Outra");
        LocalDate hoje = LocalDate.now(MetricaService.ZONA);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        String sql = "insert into metricas_empresa (empresa_id, dia, visitas, cliques_site, cliques_whatsapp, cliques_ligar) values (?,?,?,?,?,?)";
        jdbc.update(sql, loja.getId(), hoje, 5, 1, 2, 0);
        jdbc.update(sql, loja.getId(), hoje.minusDays(6), 3, 0, 0, 1);   // ainda dentro dos 7 dias
        jdbc.update(sql, loja.getId(), hoje.minusDays(7), 10, 4, 0, 0);  // 7 dias atrás = período anterior
        jdbc.update(sql, loja.getId(), hoje.minusDays(14), 99, 0, 0, 0); // fora dos dois períodos de 7
        jdbc.update(sql, outra.getId(), hoje, 50, 50, 50, 50);

        JsonNode d = desempenho(loja, 7);
        assertThat(d.get("dias").asInt()).isEqualTo(7);
        assertThat(d.get("de").asString()).isEqualTo(hoje.minusDays(6).toString());
        assertThat(d.get("ate").asString()).isEqualTo(hoje.toString());
        assertThat(d.get("atual").get("visitas").asInt()).isEqualTo(8);
        assertThat(d.get("atual").get("cliques").asInt()).isEqualTo(4);
        assertThat(d.get("anterior").get("visitas").asInt()).isEqualTo(10);
        assertThat(d.get("anterior").get("site").asInt()).isEqualTo(4);

        JsonNode porDia = d.get("porDia");
        assertThat(porDia.size()).isEqualTo(7);
        assertThat(porDia.get(0).get("dia").asString()).isEqualTo(hoje.minusDays(6).toString());
        assertThat(porDia.get(0).get("visitas").asInt()).isEqualTo(3);
        assertThat(porDia.get(3).get("visitas").asInt()).isZero();
        assertThat(porDia.get(6).get("cliques").asInt()).isEqualTo(3);

        JsonNode d30 = desempenho(loja, 30);
        assertThat(d30.get("porDia").size()).isEqualTo(30);
        assertThat(d30.get("atual").get("visitas").asInt()).isEqualTo(117);
        assertThat(d30.get("anterior").get("visitas").asInt()).isZero();
    }
}
