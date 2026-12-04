package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Integração (CR-19): o perfil sabe quais avaliações a pessoa logada já denunciou, para mostrar "Denunciada". */
@DisplayName("Integração: avaliações que a conta já denunciou (CR-19)")
class DenunciadasPorMimTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MOTIVO = "{\"motivo\":\"SPAM\"}";

    @Autowired private WebApplicationContext contexto;
    @Autowired private SessaoService sessaoService;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    private record Resposta(int status, JsonNode corpo) {}

    private Resposta chamar(MockHttpServletRequestBuilder pedido, String token) throws Exception {
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        var r = mvc.perform(pedido).andReturn().getResponse();
        String texto = r.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto));
    }

    private void denunciar(Avaliacao a, String token) throws Exception {
        Resposta r = chamar(post("/api/avaliacoes/" + a.getId() + "/denuncias").contentType(MediaType.APPLICATION_JSON).content(MOTIVO), token);
        assertThat(r.status()).isEqualTo(204);
    }

    private List<Long> denunciadas(Empresa empresa, String token) throws Exception {
        Resposta r = chamar(get("/api/empresas/" + empresa.getId() + "/avaliacoes/denunciadas-por-mim"), token);
        assertThat(r.status()).isEqualTo(200);
        List<Long> ids = new ArrayList<>();
        r.corpo().forEach(n -> ids.add(n.asLong()));
        return ids;
    }

    @Test
    @DisplayName("Devolve só as avaliações desta empresa que a própria conta denunciou")
    void listaSoAsDenunciasDaPropriaContaNaEmpresa() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Teste");
        Empresa escola = criarEmpresa("Escola Teste");
        List<Usuario> autores = criarPessoas(3);
        Avaliacao a1 = avaliacoes.save(new Avaliacao(padaria, autores.get(0), 2, null));
        Avaliacao a2 = avaliacoes.save(new Avaliacao(padaria, autores.get(1), 5, null));
        Avaliacao naEscola = avaliacoes.save(new Avaliacao(escola, autores.get(2), 1, null));

        Usuario ana = criarPessoa("Ana Teste");
        Usuario bruno = criarPessoa("Bruno Teste");
        String tokenAna = sessaoService.criar(ana);
        String tokenBruno = sessaoService.criar(bruno);

        assertThat(denunciadas(padaria, tokenAna)).isEmpty();

        denunciar(a1, tokenAna);
        denunciar(naEscola, tokenAna);
        denunciar(a2, tokenBruno);

        assertThat(denunciadas(padaria, tokenAna)).containsExactly(a1.getId());
        assertThat(denunciadas(escola, tokenAna)).containsExactly(naEscola.getId());
        assertThat(denunciadas(padaria, tokenBruno)).containsExactly(a2.getId());
    }

    @Test
    @DisplayName("A empresa também vê o que denunciou; o admin recebe lista vazia")
    void empresaEAdmin() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Teste");
        Usuario autor = criarPessoa("Autor Teste");
        Avaliacao a = avaliacoes.save(new Avaliacao(padaria, autor, 1, "ruim"));

        String tokenEmpresa = sessaoService.criar(padaria.getResponsavel());
        denunciar(a, tokenEmpresa);
        assertThat(denunciadas(padaria, tokenEmpresa)).containsExactly(a.getId());

        Usuario admin = usuarios.save(new Usuario("Administrador", "admin@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.ADMIN));
        assertThat(denunciadas(padaria, sessaoService.criar(admin))).isEmpty();
    }

    @Test
    @DisplayName("Sem login responde 401")
    void semLogin() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Teste");
        Resposta r = chamar(get("/api/empresas/" + padaria.getId() + "/avaliacoes/denunciadas-por-mim"), null);
        assertThat(r.status()).isEqualTo(401);
    }
}
