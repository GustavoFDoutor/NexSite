package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Integração (CR-20): PUT /api/conta/nome, a pessoa troca o próprio nome em "Minha conta". */
@DisplayName("Integração: trocar o próprio nome (CR-20)")
class TrocaNomeTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private WebApplicationContext contexto;
    @Autowired private SessaoService sessaoService;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    private record Resposta(int status, JsonNode corpo) {}

    private Resposta trocar(String token, String nome) throws Exception {
        var pedido = put("/api/conta/nome").contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(java.util.Map.of("nome", nome)));
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        var r = mvc.perform(pedido).andReturn().getResponse();
        String texto = r.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto));
    }

    @Test
    @DisplayName("A pessoa troca o nome: 200 com o nome gravado, e o banco muda")
    void pessoaTrocaONome() throws Exception {
        Usuario ana = criarPessoa("Ana Errada");
        Resposta r = trocar(sessaoService.criar(ana), "ana souza");

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("nome").asString()).isEqualTo("Ana Souza");
        assertThat(usuarios.findById(ana.getId()).orElseThrow().getNome()).isEqualTo("Ana Souza");
    }

    @Test
    @DisplayName("Nome vazio ou só com o primeiro nome: 400, sem mudar o banco")
    void nomeInvalido() throws Exception {
        Usuario ana = criarPessoa("Ana Souza");
        String token = sessaoService.criar(ana);

        assertThat(trocar(token, "   ").status()).isEqualTo(400);
        assertThat(trocar(token, "Ana").status()).isEqualTo(400);
        assertThat(usuarios.findById(ana.getId()).orElseThrow().getNome()).isEqualTo("Ana Souza");
    }

    @Test
    @DisplayName("Sem login: 401. Conta de empresa: 403, e o nome da empresa não muda")
    void semLoginEEmpresa() throws Exception {
        assertThat(trocar(null, "Ana Souza").status()).isEqualTo(401);

        Empresa padaria = criarEmpresa("Padaria Teste");
        Usuario dono = padaria.getResponsavel();
        assertThat(trocar(sessaoService.criar(dono), "Outro Nome").status()).isEqualTo(403);
        assertThat(usuarios.findById(dono.getId()).orElseThrow().getNome()).isEqualTo("Padaria Teste");
    }
}
