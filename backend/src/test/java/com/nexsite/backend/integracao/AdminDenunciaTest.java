package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.DenunciaRepository;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Integração: área do administrador (/api/admin), denúncias de avaliações e avaliações ocultas. */
@DisplayName("Integração: administrador, denúncias e moderação")
class AdminDenunciaTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private WebApplicationContext contexto;
    @Autowired private SessaoService sessaoService;
    @Autowired private DenunciaRepository denuncias;

    private MockMvc mvc;
    private Usuario admin;
    private String tokenAdmin;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
        admin = usuarios.save(new Usuario("Administrador", "admin@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.ADMIN));
        tokenAdmin = sessaoService.criar(admin);
    }

    private record Resposta(int status, JsonNode corpo) {
        String erro() { return corpo.get("erro").asString(); }
    }

    private Resposta chamar(MockHttpServletRequestBuilder pedido, String token) throws Exception {
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        var r = mvc.perform(pedido).andReturn().getResponse();
        String texto = r.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto));
    }

    private Resposta enviar(MockHttpServletRequestBuilder pedido, String token, String json) throws Exception {
        return chamar(pedido.contentType(MediaType.APPLICATION_JSON).content(json), token);
    }

    private Resposta denunciar(Avaliacao a, String token, String json) throws Exception {
        return enviar(post("/api/avaliacoes/" + a.getId() + "/denuncias"), token, json);
    }

    private Resposta ocultar(Avaliacao a, boolean oculta) throws Exception {
        return enviar(put("/api/admin/avaliacoes/" + a.getId() + "/oculta"), tokenAdmin, "{\"oculta\":" + oculta + "}");
    }

    private Resposta entrar(Usuario u) throws Exception {
        return enviar(post("/api/auth/login"), null, "{\"email\":\"" + u.getEmail() + "\",\"senha\":\"senha-forte-123\"}");
    }

    private Avaliacao avaliacaoDe(Empresa empresa, Usuario autor, int nota, String comentario) {
        return avaliacoes.save(new Avaliacao(empresa, autor, nota, comentario));
    }

    private List<String> nomesNaOrdem(String ordem) throws Exception {
        List<String> nomes = new ArrayList<>();
        chamar(get("/api/empresas").param("ordem", ordem), null).corpo().get("conteudo").forEach(e -> nomes.add(e.get("nome").asString()));
        return nomes;
    }

    // ---------- acesso ----------

    @Test
    @DisplayName("rotas /api/admin: 401 sem login, 403 para pessoa e empresa, 200 para o admin")
    void acessoAoAdmin() throws Exception {
        String pessoa = sessaoService.criar(criarPessoa("Maria Souza"));
        String empresa = sessaoService.criar(criarEmpresa("Padaria Pão").getResponsavel());

        for (String rota : List.of("/api/admin/resumo", "/api/admin/empresas", "/api/admin/pessoas", "/api/admin/avaliacoes", "/api/admin/denuncias")) {
            assertThat(chamar(get(rota), null).status()).as(rota).isEqualTo(401);
            assertThat(chamar(get(rota), pessoa).status()).as(rota).isEqualTo(403);
            Resposta r = chamar(get(rota), empresa);
            assertThat(r.status()).as(rota).isEqualTo(403);
            assertThat(r.erro()).isEqualTo("Acesso restrito ao administrador.");
            assertThat(chamar(get(rota), tokenAdmin).status()).as(rota).isEqualTo(200);
        }
        assertThat(enviar(put("/api/admin/avaliacoes/1/oculta"), pessoa, "{\"oculta\":true}").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("ninguém se cadastra como admin, e a conta de admin não pode ser inativada nem suspensa")
    void contaAdminProtegida() throws Exception {
        Resposta cadastro = enviar(post("/api/auth/cadastro"), null,
                "{\"nome\":\"Fulano Tal\",\"email\":\"fulano@teste.com\",\"senha\":\"senha-forte-123\",\"tipoPerfil\":\"ADMIN\"}");
        assertThat(cadastro.status()).isEqualTo(400);
        assertThat(cadastro.erro()).isEqualTo("Tipo de perfil inválido.");
        assertThat(usuarios.existsByEmail("fulano@teste.com")).isFalse();

        Resposta inativar = enviar(put("/api/conta/inativar"), tokenAdmin, "{\"senhaAtual\":\"senha-forte-123\"}");
        assertThat(inativar.status()).isEqualTo(403);
        Resposta suspender = enviar(put("/api/admin/contas/" + admin.getId() + "/suspensa"), tokenAdmin, "{\"suspensa\":true}");
        assertThat(suspender.status()).isEqualTo(400);
        assertThat(suspender.erro()).isEqualTo("A conta de administrador não pode ser suspensa.");
        assertThat(usuarios.findById(admin.getId()).orElseThrow().isAtivo()).isTrue();

        assertThat(entrar(admin).corpo().get("tipoPerfil").asString()).isEqualTo("ADMIN");
    }

    // ---------- denúncias ----------

    @Test
    @DisplayName("denunciar: pessoa e empresa avaliada podem; o autor, o admin, sem login e repetido não")
    void regrasDaDenuncia() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Usuario autor = criarPessoa("Ana Lima");
        Usuario outra = criarPessoa("Bruno Costa");
        Avaliacao a = avaliacaoDe(padaria, autor, 1, "Péssimo!");
        String tokenOutra = sessaoService.criar(outra);

        assertThat(denunciar(a, null, "{\"motivo\":\"OFENSIVA\"}").status()).isEqualTo(401);
        assertThat(denunciar(a, tokenOutra, "{}").erro()).isEqualTo("Escolha o motivo da denúncia");
        assertThat(denunciar(a, tokenOutra, "{\"motivo\":\"OFENSIVA\",\"detalhe\":\"" + "x".repeat(301) + "\"}").erro())
                .isEqualTo("O detalhe da denúncia pode ter no máximo 300 caracteres");
        assertThat(denunciar(a, tokenOutra, "{\"motivo\":\"QUALQUER\"}").status()).isEqualTo(400);

        assertThat(denunciar(a, tokenOutra, "{\"motivo\":\"OFENSIVA\",\"detalhe\":\"  xingamento  \"}").status()).isEqualTo(204);
        Resposta repetida = denunciar(a, tokenOutra, "{\"motivo\":\"SPAM\"}");
        assertThat(repetida.status()).isEqualTo(400);
        assertThat(repetida.erro()).isEqualTo("Você já denunciou esta avaliação.");

        Resposta propria = denunciar(a, sessaoService.criar(autor), "{\"motivo\":\"OUTRO\"}");
        assertThat(propria.status()).isEqualTo(400);
        assertThat(propria.erro()).isEqualTo("Você não pode denunciar a sua própria avaliação.");

        assertThat(denunciar(a, tokenAdmin, "{\"motivo\":\"OUTRO\"}").status()).isEqualTo(403);
        assertThat(denunciar(a, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"FALSA\"}").status()).isEqualTo(204);

        Resposta inexistente = enviar(post("/api/avaliacoes/999999/denuncias"), tokenOutra, "{\"motivo\":\"OUTRO\"}");
        assertThat(inexistente.status()).isEqualTo(404);

        assertThat(denuncias.count()).isEqualTo(2);
        assertThat(denuncias.findAll()).anySatisfy(d -> assertThat(d.getDetalhe()).isEqualTo("xingamento"));
        // a avaliação continua no site até o admin decidir
        assertThat(chamar(get("/api/empresas/" + padaria.getId() + "/avaliacoes"), null).corpo().get("total").asLong()).isEqualTo(1);
    }

    @Test
    @DisplayName("área de denúncias: lista com motivos; ocultar tira do perfil e da média, e resolve as denúncias")
    void ocultarAvaliacaoDenunciada() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Usuario ana = criarPessoa("Ana Lima");
        Usuario bruno = criarPessoa("Bruno Costa");
        Avaliacao ruim = avaliacaoDe(padaria, ana, 1, "Comentário ofensivo");
        avaliacaoDe(padaria, bruno, 5, "Ótimo");
        denunciar(ruim, sessaoService.criar(bruno), "{\"motivo\":\"OFENSIVA\",\"detalhe\":\"xingou o atendente\"}");
        denunciar(ruim, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"FALSA\"}");

        Resposta lista = chamar(get("/api/admin/denuncias"), tokenAdmin);
        assertThat(lista.corpo().get("totalElementos").asLong()).isEqualTo(1);
        JsonNode item = lista.corpo().get("conteudo").get(0);
        assertThat(item.get("avaliacao").get("comentario").asString()).isEqualTo("Comentário ofensivo");
        assertThat(item.get("avaliacao").get("autorEmail").asString()).isEqualTo(ana.getEmail());
        assertThat(item.get("avaliacao").get("denunciasPendentes").asLong()).isEqualTo(2);
        List<String> motivos = new ArrayList<>();
        item.get("denuncias").forEach(d -> motivos.add(d.get("motivoRotulo").asString()));
        assertThat(motivos).containsExactlyInAnyOrder("Ofensiva", "Falsa ou enganosa");
        assertThat(chamar(get("/api/admin/resumo"), tokenAdmin).corpo().get("denunciasPendentes").asLong()).isEqualTo(1);

        Resposta r = ocultar(ruim, true);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("oculta").asBoolean()).isTrue();

        // some do perfil e da média, mas nada é apagado
        JsonNode publico = chamar(get("/api/empresas/" + padaria.getId() + "/avaliacoes"), null).corpo();
        assertThat(publico.get("total").asLong()).isEqualTo(1);
        assertThat(publico.get("notaMedia").asDouble()).isEqualTo(5.0);
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).corpo().get("totalAvaliacoes").asLong()).isEqualTo(1);
        assertThat(avaliacoes.findById(ruim.getId())).isPresent();

        // denúncias resolvidas: a lista fica vazia
        assertThat(chamar(get("/api/admin/denuncias"), tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        assertThat(denuncias.findAll()).allSatisfy(d -> assertThat(d.isResolvida()).isTrue());
        JsonNode resumo = chamar(get("/api/admin/resumo"), tokenAdmin).corpo();
        assertThat(resumo.get("avaliacoesOcultas").asLong()).isEqualTo(1);
        assertThat(resumo.get("denunciasPendentes").asLong()).isZero();

        // a autora ainda vê a sua avaliação, marcada como oculta; ninguém mais pode denunciá-la
        JsonNode minhas = chamar(get("/api/avaliacoes/minhas"), sessaoService.criar(ana)).corpo();
        assertThat(minhas.get("conteudo").get(0).get("oculta").asBoolean()).isTrue();
        assertThat(denunciar(ruim, sessaoService.criar(criarPessoa("Carla Dias")), "{\"motivo\":\"SPAM\"}").status()).isEqualTo(404);

        // na lista do admin ela continua, e dá para filtrar só as ocultas
        assertThat(chamar(get("/api/admin/avaliacoes"), tokenAdmin).corpo().get("totalElementos").asLong()).isEqualTo(2);
        assertThat(chamar(get("/api/admin/avaliacoes").param("ocultas", "true"), tokenAdmin).corpo().get("totalElementos").asLong()).isEqualTo(1);

        // desfazer: a avaliação volta
        ocultar(ruim, false);
        assertThat(chamar(get("/api/empresas/" + padaria.getId() + "/avaliacoes"), null).corpo().get("total").asLong()).isEqualTo(2);
    }

    @Test
    @DisplayName("manter a avaliação denunciada: continua visível e as denúncias ficam resolvidas")
    void manterAvaliacaoDenunciada() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Avaliacao a = avaliacaoDe(padaria, criarPessoa("Ana Lima"), 2, "Demorou");
        denunciar(a, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"FALSA\"}");

        assertThat(ocultar(a, false).corpo().get("oculta").asBoolean()).isFalse();
        assertThat(chamar(get("/api/admin/denuncias"), tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        assertThat(chamar(get("/api/empresas/" + padaria.getId() + "/avaliacoes"), null).corpo().get("total").asLong()).isEqualTo(1);
        // a mesma conta não denuncia de novo
        assertThat(denunciar(a, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"OUTRO\"}").status()).isEqualTo(400);
    }

    @Test
    @DisplayName("avaliação oculta não conta no ranking 'Mais bem avaliadas'")
    void ocultaForaDoRanking() throws Exception {
        Empresa a = criarEmpresa("Empresa A");
        Empresa b = criarEmpresa("Empresa B");
        List<Usuario> pessoas = criarPessoas(4);
        Avaliacao umA = avaliacaoDe(a, pessoas.get(0), 1, null);
        Avaliacao outroUmA = avaliacaoDe(a, pessoas.get(1), 1, null);
        avaliacaoDe(a, pessoas.get(2), 5, null);
        avaliacaoDe(b, pessoas.get(3), 3, null);
        assertThat(nomesNaOrdem("melhores")).containsExactly("Empresa B", "Empresa A");

        ocultar(umA, true);
        ocultar(outroUmA, true);
        assertThat(nomesNaOrdem("melhores")).containsExactly("Empresa A", "Empresa B");
    }

    @Test
    @DisplayName("o autor pode apagar uma avaliação denunciada: as denúncias vão junto")
    void apagarAvaliacaoDenunciada() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Usuario ana = criarPessoa("Ana Lima");
        Avaliacao a = avaliacaoDe(padaria, ana, 1, "Ruim");
        denunciar(a, sessaoService.criar(padaria.getResponsavel()), "{\"motivo\":\"FALSA\"}");

        assertThat(chamar(delete("/api/empresas/" + padaria.getId() + "/avaliacoes/minha"), sessaoService.criar(ana)).status()).isEqualTo(204);
        assertThat(avaliacoes.count()).isZero();
        assertThat(denuncias.count()).isZero();
    }

    // ---------- empresas, planos e contas ----------

    @Test
    @DisplayName("admin busca empresa por nome ou e-mail e troca o plano (dias grátis somam ao que resta)")
    void planoPeloAdmin() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        criarEmpresa("Escola Saber");

        JsonNode busca = chamar(get("/api/admin/empresas").param("q", "PADARIA"), tokenAdmin).corpo();
        assertThat(busca.get("totalElementos").asLong()).isEqualTo(1);
        assertThat(busca.get("conteudo").get(0).get("email").asString()).isEqualTo(padaria.getResponsavel().getEmail());
        assertThat(chamar(get("/api/admin/empresas").param("q", padaria.getResponsavel().getEmail()), tokenAdmin)
                .corpo().get("totalElementos").asLong()).isEqualTo(1);
        assertThat(chamar(get("/api/admin/empresas").param("q", "%"), tokenAdmin).corpo().get("totalElementos").asLong()).isEqualTo(2);

        String rota = "/api/admin/empresas/" + padaria.getId() + "/plano";
        Resposta semDias = enviar(put(rota), tokenAdmin, "{\"plano\":\"GRATUITO\"}");
        assertThat(semDias.status()).isEqualTo(400);
        assertThat(semDias.erro()).isEqualTo("Informe de 1 a 365 dias grátis.");
        assertThat(enviar(put(rota), tokenAdmin, "{\"plano\":\"GRATUITO\",\"diasGratis\":366}").status()).isEqualTo(400);
        assertThat(enviar(put(rota), tokenAdmin, "{}").erro()).isEqualTo("Escolha um plano");

        Resposta dez = enviar(put(rota), tokenAdmin, "{\"plano\":\"GRATUITO\",\"diasGratis\":10}");
        assertThat(dez.status()).isEqualTo(200);
        Instant ate = Instant.parse(dez.corpo().get("gratisAte").asString());
        assertThat(Duration.between(Instant.now(), ate).toHours()).isCloseTo(240, within(1L));

        Instant mais = Instant.parse(enviar(put(rota), tokenAdmin, "{\"plano\":\"GRATUITO\",\"diasGratis\":5}").corpo().get("gratisAte").asString());
        // o banco guarda microssegundos: compara em segundos
        assertThat(Math.round(Duration.between(ate, mais).toMillis() / 1000.0)).isEqualTo(Duration.ofDays(5).toSeconds());

        Resposta patrocinado = enviar(put(rota), tokenAdmin, "{\"plano\":\"PATROCINADO\",\"diasGratis\":5}");
        assertThat(patrocinado.corpo().get("plano").asString()).isEqualTo("PATROCINADO");
        assertThat(patrocinado.corpo().get("gratisAte").isNull()).isTrue();
        Empresa salva = empresas.findById(padaria.getId()).orElseThrow();
        assertThat(salva.getPlano()).isEqualTo(Plano.PATROCINADO);
        assertThat(salva.getGratisAte()).isNull();

        assertThat(enviar(put("/api/admin/empresas/999999/plano"), tokenAdmin, "{\"plano\":\"NORMAL\"}").status()).isEqualTo(404);
    }

    @Test
    @DisplayName("admin encerra o grátis: o anúncio sai do site até a empresa escolher um plano")
    void encerrarGratisPeloAdmin() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        padaria.setPlano(Plano.GRATUITO);
        padaria.setGratisAte(Instant.now().plus(Duration.ofDays(20)));
        empresas.save(padaria);
        String rota = "/api/admin/empresas/" + padaria.getId() + "/encerrar-gratis";
        String perfil = "/api/empresas/" + padaria.getId();
        String tokenDono = sessaoService.criar(padaria.getResponsavel());
        assertThat(chamar(get(perfil), null).status()).isEqualTo(200);

        // só o admin pode
        assertThat(chamar(put(rota), null).status()).isEqualTo(401);
        assertThat(chamar(put(rota), sessaoService.criar(criarPessoa("Ana Souza"))).status()).isEqualTo(403);
        assertThat(chamar(put(rota), tokenDono).status()).isEqualTo(403);
        assertThat(empresas.findById(padaria.getId()).orElseThrow().getGratisAte()).isAfter(Instant.now());

        Resposta encerrado = chamar(put(rota), tokenAdmin);
        assertThat(encerrado.status()).isEqualTo(200);
        assertThat(encerrado.corpo().get("gratisVencido").asBoolean()).isTrue();
        assertThat(encerrado.corpo().get("plano").asString()).isEqualTo("GRATUITO");
        assertThat(empresas.findById(padaria.getId()).orElseThrow().getGratisAte()).isBeforeOrEqualTo(Instant.now());

        // fora do site; a empresa vê o aviso em "Minha empresa"
        assertThat(chamar(get(perfil), null).status()).isEqualTo(404);
        assertThat(chamar(get("/api/empresas"), null).corpo().get("totalElementos").asLong()).isZero();
        assertThat(chamar(get("/api/empresas/minha"), tokenDono).corpo().get("gratisVencido").asBoolean()).isTrue();

        // de novo (já vencido) é recusado
        Resposta deNovo = chamar(put(rota), tokenAdmin);
        assertThat(deNovo.status()).isEqualTo(400);
        assertThat(deNovo.erro()).isEqualTo("Esta empresa não está no período grátis.");

        // a empresa escolhe um plano e volta ao site
        assertThat(enviar(put("/api/empresas/minha/plano"), tokenDono, "{\"plano\":\"NORMAL\"}").status()).isEqualTo(200);
        assertThat(chamar(get(perfil), null).status()).isEqualTo(200);

        // empresa em outro plano também é recusada; empresa que não existe dá 404
        assertThat(chamar(put(rota), tokenAdmin).erro()).isEqualTo("Esta empresa não está no período grátis.");
        assertThat(chamar(put("/api/admin/empresas/999999/encerrar-gratis"), tokenAdmin).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("resumo: empresas por plano, no site, grátis acabando em 7 dias e vencidos")
    void resumoDosNumeros() throws Exception {
        Empresa normal = criarEmpresa("Normal");
        Empresa acabando = criarEmpresa("Acabando");
        acabando.setPlano(Plano.GRATUITO);
        acabando.setGratisAte(Instant.now().plus(Duration.ofDays(3)));
        empresas.save(acabando);
        Empresa longe = criarEmpresa("Longe");
        longe.setPlano(Plano.GRATUITO);
        longe.setGratisAte(Instant.now().plus(Duration.ofDays(20)));
        empresas.save(longe);
        Empresa vencida = criarEmpresa("Vencida");
        vencida.setPlano(Plano.GRATUITO);
        vencida.setGratisAte(Instant.now().minus(Duration.ofDays(1)));
        empresas.save(vencida);
        criarPessoas(2);
        avaliacaoDe(normal, criarPessoa("Ana Lima"), 4, null);

        JsonNode r = chamar(get("/api/admin/resumo"), tokenAdmin).corpo();
        assertThat(r.get("empresasPorPlano").get("GRATUITO").asLong()).isEqualTo(3);
        assertThat(r.get("empresasPorPlano").get("NORMAL").asLong()).isEqualTo(1);
        assertThat(r.get("empresasPorPlano").get("PATROCINADO").asLong()).isZero();
        assertThat(r.get("empresasNoSite").asLong()).isEqualTo(3);
        assertThat(r.get("gratisAcabandoEm7Dias").asLong()).isEqualTo(1);
        assertThat(r.get("gratisVencidos").asLong()).isEqualTo(1);
        assertThat(r.get("pessoas").asLong()).isEqualTo(3); // o admin não conta como pessoa
        assertThat(r.get("avaliacoes").asLong()).isEqualTo(1);
    }

    @Test
    @DisplayName("conta suspensa: sai do site, sessões acabam, o login é recusado até o admin reativar")
    void suspenderEReativar() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Pão");
        Usuario dono = padaria.getResponsavel();
        Usuario maria = criarPessoa("Maria Souza");
        String tokenDono = sessaoService.criar(dono);

        Resposta r = enviar(put("/api/admin/contas/" + dono.getId() + "/suspensa"), tokenAdmin, "{\"suspensa\":true}");
        assertThat(r.corpo().get("situacao").asString()).isEqualTo("SUSPENSA");
        assertThat(sessaoService.usuarioDoToken(tokenDono)).isEmpty();
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).status()).isEqualTo(404);

        Resposta login = entrar(dono);
        assertThat(login.status()).isEqualTo(403);
        assertThat(login.erro()).isEqualTo("Esta conta foi suspensa pela administração do NexSite.");
        assertThat(usuarios.findById(dono.getId()).orElseThrow().isAtivo()).isFalse(); // o login não reativou

        assertThat(chamar(get("/api/admin/empresas"), tokenAdmin).corpo().get("conteudo").get(0).get("situacao").asString()).isEqualTo("SUSPENSA");

        enviar(put("/api/admin/contas/" + dono.getId() + "/suspensa"), tokenAdmin, "{\"suspensa\":false}");
        assertThat(entrar(dono).status()).isEqualTo(200);
        assertThat(chamar(get("/api/empresas/" + padaria.getId()), null).status()).isEqualTo(200);

        // pessoas: busca e suspensão
        JsonNode pessoas = chamar(get("/api/admin/pessoas").param("q", "maria"), tokenAdmin).corpo();
        assertThat(pessoas.get("totalElementos").asLong()).isEqualTo(1);
        assertThat(pessoas.get("conteudo").get(0).get("situacao").asString()).isEqualTo("ATIVA");
        enviar(put("/api/admin/contas/" + maria.getId() + "/suspensa"), tokenAdmin, "{\"suspensa\":true}");
        assertThat(entrar(maria).status()).isEqualTo(403);
        assertThat(enviar(put("/api/admin/contas/999999/suspensa"), tokenAdmin, "{\"suspensa\":true}").status()).isEqualTo(404);
    }
}
