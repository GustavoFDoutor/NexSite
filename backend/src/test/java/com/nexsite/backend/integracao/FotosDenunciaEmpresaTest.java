package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.DenunciaEmpresaRepository;
import com.nexsite.backend.repository.FotoEmpresaRepository;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Integração: logo e galeria das empresas, e denúncias de empresas (com a moderação do admin). */
@DisplayName("Integração: fotos das empresas e denúncias de empresas")
class FotosDenunciaEmpresaTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private WebApplicationContext contexto;
    @Autowired private SessaoService sessaoService;
    @Autowired private FotoEmpresaRepository fotos;
    @Autowired private DenunciaEmpresaRepository denunciasEmpresa;

    private MockMvc mvc;
    private String tokenAdmin;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        Usuario admin = usuarios.save(new Usuario("Administrador", "admin@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.ADMIN));
        tokenAdmin = sessaoService.criar(admin);
    }

    private record Resposta(int status, JsonNode corpo, MockHttpServletResponse bruta) {
        String erro() { return corpo.get("erro").asString(); }
    }

    private Resposta chamar(AbstractMockHttpServletRequestBuilder<?> pedido, String token) throws Exception {
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        MockHttpServletResponse r = mvc.perform(pedido).andReturn().getResponse();
        boolean json = r.getContentType() != null && r.getContentType().startsWith("application/json");
        String texto = json ? r.getContentAsString(StandardCharsets.UTF_8) : "";
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto), r);
    }

    private Resposta enviar(MockHttpServletRequestBuilder pedido, String token, String json) throws Exception {
        return chamar(pedido.contentType(MediaType.APPLICATION_JSON).content(json), token);
    }

    private static byte[] png(int largura, int altura) throws Exception {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB), "png", saida);
        return saida.toByteArray();
    }

    private Resposta subir(HttpMethod metodo, String rota, String token, byte[] bytes) throws Exception {
        var pedido = multipart(metodo, rota).file(new MockMultipartFile("arquivo", "foto.png", "image/png", bytes));
        return chamar(pedido, token);
    }

    private Resposta enviarLogo(String token, byte[] bytes) throws Exception {
        return subir(HttpMethod.PUT, "/api/empresas/minha/logo", token, bytes);
    }

    private Resposta adicionarFoto(String token, byte[] bytes) throws Exception {
        return subir(HttpMethod.POST, "/api/empresas/minha/fotos", token, bytes);
    }

    private static List<Long> ids(JsonNode lista) {
        List<Long> saida = new ArrayList<>();
        lista.forEach(n -> saida.add(n.asLong()));
        return saida;
    }

    // ---------- fotos ----------

    @Test
    @DisplayName("logo: enviar, aparecer na busca e no perfil, ser servido como imagem, trocar (o antigo some) e remover")
    void logo() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        String token = sessaoService.criar(padaria.getResponsavel());

        Resposta r = enviarLogo(token, png(800, 800));
        assertThat(r.status()).isEqualTo(200);
        long logo = r.corpo().get("logoId").asLong();
        assertThat(r.corpo().get("maxFotos").asInt()).isEqualTo(6);

        assertThat(chamar(get("/api/empresas"), null).corpo().get("conteudo").get(0).get("logoId").asLong()).isEqualTo(logo);
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).corpo().get("logoId").asLong()).isEqualTo(logo);

        Resposta imagem = chamar(get("/api/fotos/" + logo), null);
        assertThat(imagem.status()).isEqualTo(200);
        assertThat(imagem.bruta().getContentType()).isEqualTo("image/png");
        assertThat(imagem.bruta().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        BufferedImage lida = ImageIO.read(new java.io.ByteArrayInputStream(imagem.bruta().getContentAsByteArray()));
        assertThat(lida.getWidth()).isEqualTo(400); // o logo é reduzido para até 400 px

        long novo = enviarLogo(token, png(100, 100)).corpo().get("logoId").asLong();
        assertThat(novo).isNotEqualTo(logo);
        assertThat(chamar(get("/api/fotos/" + logo), null).status()).isEqualTo(404);
        assertThat(fotos.count()).isEqualTo(1);

        Resposta removido = chamar(delete("/api/empresas/minha/logo"), token);
        assertThat(removido.corpo().get("logoId").isNull()).isTrue();
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).corpo().get("logoId").isNull()).isTrue();
    }

    @Test
    @DisplayName("galeria: até 6 fotos (a 7ª dá 400), aparece no perfil na ordem, e só a dona remove as dela")
    void galeria() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Empresa outra = criarEmpresa("Outra Loja");
        String token = sessaoService.criar(padaria.getResponsavel());

        List<Long> enviadas = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Resposta r = adicionarFoto(token, png(50 + i, 50));
            assertThat(r.status()).as("foto %d", i + 1).isEqualTo(200);
            enviadas = ids(r.corpo().get("fotos"));
        }
        assertThat(enviadas).hasSize(6);
        Resposta setima = adicionarFoto(token, png(10, 10));
        assertThat(setima.status()).isEqualTo(400);
        assertThat(setima.erro()).isEqualTo("Você já tem 6 fotos. Remova uma para adicionar outra.");

        assertThat(ids(chamar(get("/api/empresas/" + padaria.getId()), null).corpo().get("fotos"))).isEqualTo(enviadas);
        assertThat(ids(chamar(get("/api/empresas/minha/fotos"), token).corpo().get("fotos"))).isEqualTo(enviadas);

        // outra empresa não remove a foto da padaria
        String tokenOutra = sessaoService.criar(outra.getResponsavel());
        assertThat(chamar(delete("/api/empresas/minha/fotos/" + enviadas.get(0)), tokenOutra).status()).isEqualTo(404);

        Resposta removida = chamar(delete("/api/empresas/minha/fotos/" + enviadas.get(0)), token);
        assertThat(ids(removida.corpo().get("fotos"))).isEqualTo(enviadas.subList(1, 6));
        assertThat(adicionarFoto(token, png(10, 10)).status()).isEqualTo(200); // abriu vaga
    }

    @Test
    @DisplayName("fotos: 401 sem login, 403 para pessoa, 400 para arquivo que não é imagem")
    void fotosRecusadas() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        String token = sessaoService.criar(padaria.getResponsavel());

        assertThat(enviarLogo(null, png(10, 10)).status()).isEqualTo(401);
        Resposta pessoa = enviarLogo(sessaoService.criar(criarPessoa("Maria Souza")), png(10, 10));
        assertThat(pessoa.status()).isEqualTo(403);
        assertThat(pessoa.erro()).isEqualTo("Apenas contas de empresa têm fotos.");

        Resposta texto = adicionarFoto(token, "isto não é uma imagem".getBytes(StandardCharsets.UTF_8));
        assertThat(texto.status()).isEqualTo(400);
        assertThat(texto.erro()).isEqualTo("Envie uma imagem JPEG ou PNG.");
        Resposta semArquivo = chamar(multipart(HttpMethod.POST, "/api/empresas/minha/fotos"), token);
        assertThat(semArquivo.status()).isEqualTo(400);
        assertThat(semArquivo.erro()).isEqualTo("Escolha uma imagem.");
        assertThat(fotos.count()).isZero();
    }

    @Test
    @DisplayName("empresa fora do site (grátis vencido): as fotos dela também não abrem")
    void fotoDeEmpresaForaDoSite() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        String token = sessaoService.criar(padaria.getResponsavel());
        long logo = enviarLogo(token, png(10, 10)).corpo().get("logoId").asLong();
        assertThat(chamar(get("/api/fotos/" + logo), null).status()).isEqualTo(200);

        padaria.setPlano(Plano.GRATUITO);
        padaria.setGratisAte(Instant.now().minusSeconds(60));
        empresas.save(padaria);
        assertThat(chamar(get("/api/fotos/" + logo), null).status()).isEqualTo(404);
        assertThat(chamar(get("/api/fotos/999999"), null).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("admin vê logo e fotos na lista de empresas e remove uma imagem imprópria; pessoa não pode")
    void adminRemoveFoto() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        String token = sessaoService.criar(padaria.getResponsavel());
        long logo = enviarLogo(token, png(10, 10)).corpo().get("logoId").asLong();
        long foto = ids(adicionarFoto(token, png(10, 10)).corpo().get("fotos")).get(0);

        JsonNode item = chamar(get("/api/admin/empresas"), tokenAdmin).corpo().get("conteudo").get(0);
        assertThat(item.get("logoId").asLong()).isEqualTo(logo);
        assertThat(ids(item.get("fotos"))).containsExactly(foto);

        assertThat(chamar(delete("/api/admin/fotos/" + foto), sessaoService.criar(criarPessoa("Maria Souza"))).status()).isEqualTo(403);
        assertThat(chamar(delete("/api/admin/fotos/" + foto), tokenAdmin).status()).isEqualTo(204);
        assertThat(chamar(delete("/api/admin/fotos/" + logo), tokenAdmin).status()).isEqualTo(204);
        assertThat(chamar(delete("/api/admin/fotos/" + logo), tokenAdmin).status()).isEqualTo(404);
        assertThat(fotos.count()).isZero();
    }

    // ---------- denúncias de empresas ----------

    private Resposta denunciar(Empresa e, String token, String json) throws Exception {
        return enviar(post("/api/empresas/" + e.getId() + "/denuncias"), token, json);
    }

    @Test
    @DisplayName("denunciar empresa: pessoa e outra empresa podem; a própria, o admin, sem login e repetido (pendente) não")
    void regrasDaDenunciaDeEmpresa() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Empresa concorrente = criarEmpresa("Concorrente");
        String tokenMaria = sessaoService.criar(criarPessoa("Maria Souza"));

        assertThat(denunciar(padaria, null, "{\"motivo\":\"FOTO\"}").status()).isEqualTo(401);
        assertThat(denunciar(padaria, tokenMaria, "{}").erro()).isEqualTo("Escolha o motivo da denúncia");
        assertThat(denunciar(padaria, tokenMaria, "{\"motivo\":\"ERRADO\"}").status()).isEqualTo(400);

        assertThat(denunciar(padaria, tokenMaria, "{\"motivo\":\"CATEGORIA\",\"detalhe\":\" É uma loja, não padaria \"}").status()).isEqualTo(204);
        Resposta repetida = denunciar(padaria, tokenMaria, "{\"motivo\":\"NOME\"}");
        assertThat(repetida.status()).isEqualTo(400);
        assertThat(repetida.erro()).isEqualTo("Você já denunciou esta empresa.");

        Resposta propria = denunciar(padaria, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"OUTRO\"}");
        assertThat(propria.status()).isEqualTo(400);
        assertThat(propria.erro()).isEqualTo("Você não pode denunciar a sua própria empresa.");

        assertThat(denunciar(padaria, tokenAdmin, "{\"motivo\":\"OUTRO\"}").status()).isEqualTo(403);
        assertThat(denunciar(padaria, sessaoService.criar(concorrente.getResponsavel()), "{\"motivo\":\"GOLPE\"}").status()).isEqualTo(204);
        assertThat(enviar(post("/api/empresas/999999/denuncias"), tokenMaria, "{\"motivo\":\"OUTRO\"}").status()).isEqualTo(404);

        assertThat(denunciasEmpresa.count()).isEqualTo(2);
        assertThat(denunciasEmpresa.findAll()).anySatisfy(d -> assertThat(d.getDetalhe()).isEqualTo("É uma loja, não padaria"));
        // a empresa continua no site até o admin decidir
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("admin vê as empresas denunciadas e encerra; depois disso a mesma conta pode denunciar de novo")
    void encerrarDenunciasDeEmpresa() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        String token = sessaoService.criar(padaria.getResponsavel());
        long logo = enviarLogo(token, png(10, 10)).corpo().get("logoId").asLong();
        String tokenMaria = sessaoService.criar(criarPessoa("Maria Souza"));
        denunciar(padaria, tokenMaria, "{\"motivo\":\"FOTO\",\"detalhe\":\"Logo ofensivo\"}");

        JsonNode resumo = chamar(get("/api/admin/resumo"), tokenAdmin).corpo();
        assertThat(resumo.get("denunciasEmpresasPendentes").asLong()).isEqualTo(1);

        Resposta lista = chamar(get("/api/admin/denuncias-empresas"), tokenAdmin);
        assertThat(lista.status()).isEqualTo(200);
        JsonNode item = lista.corpo().get("conteudo").get(0);
        assertThat(item.get("empresa").get("nome").asString()).isEqualTo("Padaria Pão");
        assertThat(item.get("empresa").get("logoId").asLong()).isEqualTo(logo);
        assertThat(item.get("denuncias").get(0).get("motivoRotulo").asString()).isEqualTo("Foto ou logo impróprio");
        assertThat(item.get("denuncias").get(0).get("detalhe").asString()).isEqualTo("Logo ofensivo");
        assertThat(chamar(get("/api/admin/denuncias-empresas"), tokenMaria).status()).isEqualTo(403);

        // o admin remove o logo e encerra as denúncias
        chamar(delete("/api/admin/fotos/" + logo), tokenAdmin);
        Resposta encerrar = chamar(put("/api/admin/empresas/" + padaria.getId() + "/denuncias/encerrar"), tokenAdmin);
        assertThat(encerrar.corpo().get("encerradas").asInt()).isEqualTo(1);
        assertThat(chamar(get("/api/admin/denuncias-empresas"), tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).status()).isEqualTo(200);

        // a empresa pode ter mudado: denunciar de novo é permitido
        assertThat(denunciar(padaria, tokenMaria, "{\"motivo\":\"NOME\"}").status()).isEqualTo(204);
        assertThat(chamar(put("/api/admin/empresas/999999/denuncias/encerrar"), tokenAdmin).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("suspender a conta de uma empresa denunciada também encerra as denúncias dela")
    void suspenderEncerraDenuncias() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        denunciar(padaria, sessaoService.criar(criarPessoa("Maria Souza")), "{\"motivo\":\"GOLPE\"}");

        enviar(put("/api/admin/contas/" + padaria.getResponsavel().getId() + "/suspensa"), tokenAdmin, "{\"suspensa\":true}");
        assertThat(chamar(get("/api/admin/denuncias-empresas"), tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        assertThat(denunciasEmpresa.findAll()).allSatisfy(d -> assertThat(d.isResolvida()).isTrue());
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).status()).isEqualTo(404);
    }
}
