package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Plano;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integração da camada web: controllers + GlobalExceptionHandler + CORS + serviços + banco.
 * Usa o MockMvc (as requisições não passam pela rede, mas passam por todo o Spring MVC).
 */
@DisplayName("Integração: controllers, erros HTTP e CORS")
class ApiControllersTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private SessaoService sessaoService;

    private MockMvc mvc;

    @BeforeEach
    void prepararMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    private record Resposta(int status, JsonNode corpo, MockHttpServletResponse bruta) {
        String erro() { return corpo.get("erro").asString(); }
    }

    private Resposta chamar(RequestBuilder pedido) throws Exception {
        MockHttpServletResponse r = mvc.perform(pedido).andReturn().getResponse();
        String texto = r.getContentAsString(StandardCharsets.UTF_8);
        return new Resposta(r.getStatus(), texto.isBlank() ? null : JSON.readTree(texto), r);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- cadastro e login ----------

    @Test
    @DisplayName("cadastro com senha curta: 400 com a mensagem do campo")
    void senhaCurta() throws Exception {
        Resposta r = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Ana\",\"email\":\"ana@teste.com\",\"senha\":\"123\",\"tipoPerfil\":\"USUARIO\"}"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.erro()).isEqualTo("A senha deve ter entre 8 e 72 caracteres");
        assertThat(r.corpo().get("campos").has("senha")).isTrue();
    }

    @Test
    @DisplayName("bug corrigido: nome com mais de 150 caracteres dá 400 (antes estourava a coluna do banco e dava 500)")
    void nomeMuitoLongo() throws Exception {
        String corpo = "{\"nome\":\"%s\",\"email\":\"%s\",\"senha\":\"senha-forte-123\",\"tipoPerfil\":\"USUARIO\"}";

        Resposta longo = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content(corpo.formatted("N".repeat(300), "longo@teste.com")));
        assertThat(longo.status()).isEqualTo(400);
        assertThat(longo.erro()).isEqualTo("O nome deve ter no máximo 150 caracteres");

        Resposta limite = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content(corpo.formatted("N".repeat(74) + " " + "N".repeat(75), "limite@teste.com")));
        assertThat(limite.status()).isEqualTo(200);
    }

    @Test
    @DisplayName("minhas avaliações: só as da pessoa logada, da mais nova para a mais antiga, com o nome da empresa")
    void minhasAvaliacoes() throws Exception {
        Empresa padaria = criarEmpresa("Padaria Boa");
        Empresa escola = criarEmpresa("Escola Nova");
        Usuario maria = criarPessoa("Maria Souza");
        Usuario joao = criarPessoa("João Lima");
        avaliar(padaria, List.of(maria), 5);
        avaliar(escola, List.of(maria), 3);
        avaliar(padaria, List.of(joao), 1); // de outra pessoa: não aparece para a Maria

        Resposta r = chamar(get("/api/avaliacoes/minhas").header("Authorization", bearer(sessaoService.criar(maria))));
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("totalElementos").asLong()).isEqualTo(2);
        JsonNode primeira = r.corpo().get("conteudo").get(0);
        assertThat(primeira.get("empresaNome").asString()).isEqualTo("Escola Nova");
        assertThat(primeira.get("empresaId").asLong()).isEqualTo(escola.getId());
        assertThat(primeira.get("nota").asInt()).isEqualTo(3);
        assertThat(r.corpo().get("conteudo").get(1).get("empresaNome").asString()).isEqualTo("Padaria Boa");

        Resposta paginada = chamar(get("/api/avaliacoes/minhas").param("tamanho", "1").param("pagina", "1")
                .header("Authorization", bearer(sessaoService.criar(maria))));
        assertThat(paginada.corpo().get("conteudo").size()).isEqualTo(1);
        assertThat(paginada.corpo().get("totalPaginas").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("minhas avaliações: 401 sem login e 403 para conta de empresa")
    void minhasAvaliacoesSemPermissao() throws Exception {
        assertThat(chamar(get("/api/avaliacoes/minhas")).status()).isEqualTo(401);

        Empresa loja = criarEmpresa("Loja");
        Resposta empresa = chamar(get("/api/avaliacoes/minhas").header("Authorization", bearer(sessaoService.criar(loja.getResponsavel()))));
        assertThat(empresa.status()).isEqualTo(403);
        assertThat(empresa.erro()).isEqualTo("Apenas contas de usuário têm avaliações.");
    }

    // ---------- trocar senha e e-mail ----------

    private Resposta trocar(String rota, String token, String json) throws Exception {
        var pedido = put("/api/conta/" + rota).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) pedido.header("Authorization", bearer(token));
        return chamar(pedido);
    }

    @Test
    @DisplayName("trocar senha: 204, a senha nova entra, a antiga não, e só a sessão de quem trocou continua")
    void trocarSenha() throws Exception {
        Usuario maria = criarPessoa("Maria Souza");
        String tokenAqui = sessaoService.criar(maria);
        String tokenOutroAparelho = sessaoService.criar(maria);

        Resposta r = trocar("senha", tokenAqui, "{\"senhaAtual\":\"senha-forte-123\",\"novaSenha\":\"outra-senha-456\"}");
        assertThat(r.status()).isEqualTo(204);

        assertThat(encoder.matches("outra-senha-456", usuarios.findById(maria.getId()).orElseThrow().getSenha())).isTrue();
        assertThat(sessaoService.usuarioDoToken(tokenAqui)).isPresent();
        assertThat(sessaoService.usuarioDoToken(tokenOutroAparelho)).isEmpty();

        String login = "{\"email\":\"" + maria.getEmail() + "\",\"senha\":\"%s\"}";
        assertThat(chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login.formatted("senha-forte-123"))).status()).isEqualTo(401);
        assertThat(chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login.formatted("outra-senha-456"))).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("trocar senha: 401 sem login; senha atual errada, nova curta ou igual dão 400 e nada muda")
    void trocarSenhaRecusada() throws Exception {
        assertThat(trocar("senha", null, "{\"senhaAtual\":\"senha-forte-123\",\"novaSenha\":\"outra-senha-456\"}").status()).isEqualTo(401);

        Usuario maria = criarPessoa("Maria Souza");
        String token = sessaoService.criar(maria);

        Resposta errada = trocar("senha", token, "{\"senhaAtual\":\"nao-e-essa\",\"novaSenha\":\"outra-senha-456\"}");
        assertThat(errada.status()).isEqualTo(400); // 400, não 401: a pessoa continua logada
        assertThat(errada.erro()).isEqualTo("A senha atual está incorreta.");

        Resposta curta = trocar("senha", token, "{\"senhaAtual\":\"senha-forte-123\",\"novaSenha\":\"123\"}");
        assertThat(curta.status()).isEqualTo(400);
        assertThat(curta.erro()).isEqualTo("A nova senha deve ter entre 8 e 72 caracteres");

        Resposta igual = trocar("senha", token, "{\"senhaAtual\":\"senha-forte-123\",\"novaSenha\":\"senha-forte-123\"}");
        assertThat(igual.erro()).isEqualTo("A nova senha deve ser diferente da atual.");

        Resposta vazia = trocar("senha", token, "{\"novaSenha\":\"\"}");
        assertThat(vazia.erro()).isEqualTo("Informe a senha atual");

        assertThat(sessaoService.usuarioDoToken(token)).isPresent();
        assertThat(encoder.matches("senha-forte-123", usuarios.findById(maria.getId()).orElseThrow().getSenha())).isTrue();
    }

    // ---------- inativar a conta ----------

    private Resposta entrar(Usuario usuario) throws Exception {
        return chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + usuario.getEmail() + "\",\"senha\":\"senha-forte-123\"}"));
    }

    private List<String> nomesNaBusca(String token) throws Exception {
        var pedido = get("/api/empresas").param("tamanho", "50");
        if (token != null) pedido.param("favoritas", "true").header("Authorization", bearer(token));
        List<String> nomes = new java.util.ArrayList<>();
        chamar(pedido).corpo().get("conteudo").forEach(e -> nomes.add(e.get("nome").asString()));
        return nomes;
    }

    @Test
    @DisplayName("empresa inativa some de tudo (busca, home, perfil, favoritas, minhas avaliações) e entrar de novo reativa")
    void empresaInativaEReativada() throws Exception {
        Empresa visivel = criarEmpresa("Padaria Visível");
        Empresa loja = criarEmpresa("Loja Pausada");
        Usuario maria = criarPessoa("Maria Souza");
        avaliar(loja, List.of(maria), 5);
        favoritar(maria, loja);
        String tokenMaria = sessaoService.criar(maria);
        String tokenLoja = sessaoService.criar(loja.getResponsavel());

        Resposta r = trocar("inativar", tokenLoja, "{\"senhaAtual\":\"senha-forte-123\"}");
        assertThat(r.status()).isEqualTo(204);
        assertThat(sessaoService.usuarioDoToken(tokenLoja)).isEmpty(); // todas as sessões acabam

        assertThat(nomesNaBusca(null)).containsExactly(visivel.getResponsavel().getNome());
        assertThat(nomesNaBusca(tokenMaria)).isEmpty(); // nem na lista de favoritas
        assertThat(chamar(get("/api/empresas/resumo")).corpo().get("total").asLong()).isEqualTo(1);
        assertThat(chamar(get("/api/empresas/" + loja.getId())).status()).isEqualTo(404);
        assertThat(chamar(get("/api/empresas/" + loja.getId() + "/avaliacoes")).status()).isEqualTo(404);
        assertThat(chamar(put("/api/favoritos/" + loja.getId()).header("Authorization", bearer(tokenMaria))).status()).isEqualTo(404);
        assertThat(chamar(get("/api/avaliacoes/minhas").header("Authorization", bearer(tokenMaria))).corpo().get("totalElementos").asLong()).isZero();

        // Entrar de novo reativa: tudo volta, inclusive a avaliação e o favorito da Maria
        Resposta login = entrar(loja.getResponsavel());
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.corpo().get("reativada").asBoolean()).isTrue();
        assertThat(chamar(get("/api/empresas/" + loja.getId())).corpo().get("totalAvaliacoes").asLong()).isEqualTo(1);
        assertThat(nomesNaBusca(tokenMaria)).contains("Loja Pausada");

        assertThat(entrar(loja.getResponsavel()).corpo().get("reativada").asBoolean()).isFalse();
    }

    // ---------- planos ----------

    private Empresa comPlano(Empresa e, Plano plano, java.time.Instant gratisAte) {
        e.setPlano(plano);
        e.setGratisAte(gratisAte);
        return empresas.save(e);
    }

    private List<String> nomesNaOrdem(String ordem) throws Exception {
        List<String> nomes = new java.util.ArrayList<>();
        chamar(get("/api/empresas").param("ordem", ordem)).corpo().get("conteudo").forEach(e -> nomes.add(e.get("nome").asString()));
        return nomes;
    }

    @Test
    @DisplayName("plano gratuito vencido: some do site; escolher Normal traz de volta (o gratuito em dia aparece)")
    void gratuitoVencido() throws Exception {
        java.time.Instant agora = java.time.Instant.now();
        Empresa emDia = comPlano(criarEmpresa("Loja Em Dia"), Plano.GRATUITO, agora.plus(java.time.Duration.ofDays(10)));
        Empresa vencida = comPlano(criarEmpresa("Loja Vencida"), Plano.GRATUITO, agora.minus(java.time.Duration.ofDays(1)));
        Usuario maria = criarPessoa("Maria Souza");
        String tokenMaria = sessaoService.criar(maria);
        String tokenVencida = sessaoService.criar(vencida.getResponsavel());

        assertThat(nomesNaBusca(null)).containsExactly("Loja Em Dia");
        assertThat(chamar(get("/api/empresas/resumo")).corpo().get("total").asLong()).isEqualTo(1);
        assertThat(chamar(get("/api/empresas/" + vencida.getId())).status()).isEqualTo(404);
        assertThat(chamar(put("/api/empresas/" + vencida.getId() + "/avaliacoes/minha").header("Authorization", bearer(tokenMaria))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nota\":5}")).status()).isEqualTo(404);
        assertThat(chamar(get("/api/empresas/" + emDia.getId())).status()).isEqualTo(200);

        // o dono continua entrando e vê o aviso na "Minha empresa"
        Resposta minha = chamar(get("/api/empresas/minha").header("Authorization", bearer(tokenVencida)));
        assertThat(minha.corpo().get("plano").asString()).isEqualTo("GRATUITO");
        assertThat(minha.corpo().get("gratisVencido").asBoolean()).isTrue();
        assertThat(minha.corpo().get("noSite").asBoolean()).isFalse();

        Resposta normal = chamar(put("/api/empresas/minha/plano").header("Authorization", bearer(tokenVencida))
                .contentType(MediaType.APPLICATION_JSON).content("{\"plano\":\"NORMAL\"}"));
        assertThat(normal.status()).isEqualTo(200);
        assertThat(normal.corpo().get("planoRotulo").asString()).isEqualTo("Normal");
        assertThat(normal.corpo().get("noSite").asBoolean()).isTrue();
        assertThat(normal.corpo().get("gratisAte").isNull()).isTrue();
        assertThat(chamar(get("/api/empresas/" + vencida.getId())).status()).isEqualTo(200);
        assertThat(nomesNaBusca(null)).containsExactlyInAnyOrder("Loja Em Dia", "Loja Vencida");
    }

    @Test
    @DisplayName("patrocinada vem no topo da busca e dos destaques, mas não muda o ranking 'Mais bem avaliadas'")
    void patrocinadaNoTopo() throws Exception {
        Empresa alfa = criarEmpresa("Alfa");
        Empresa beta = comPlano(criarEmpresa("Beta Patrocinada"), Plano.PATROCINADO, null);
        Empresa gama = criarEmpresa("Gama");
        List<Usuario> pessoas = criarPessoas(3);
        avaliar(alfa, pessoas, 5, 5, 5);
        avaliar(beta, pessoas, 2, 2, 2);
        avaliar(gama, pessoas, 4, 4, 4);

        assertThat(nomesNaOrdem("recentes")).containsExactly("Beta Patrocinada", "Gama", "Alfa");
        assertThat(nomesNaOrdem("nome")).containsExactly("Beta Patrocinada", "Alfa", "Gama");
        assertThat(nomesNaOrdem("melhores")).containsExactly("Alfa", "Gama", "Beta Patrocinada"); // ranking honesto
        assertThat(nomesNaOrdem("destaques")).containsExactly("Beta Patrocinada", "Alfa", "Gama");

        Resposta lista = chamar(get("/api/empresas").param("ordem", "recentes"));
        assertThat(lista.corpo().get("conteudo").get(0).get("patrocinada").asBoolean()).isTrue();
        assertThat(lista.corpo().get("conteudo").get(1).get("patrocinada").asBoolean()).isFalse();
        assertThat(chamar(get("/api/empresas/" + beta.getId())).corpo().get("patrocinada").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("trocar plano: 401 sem login, 403 para pessoa, 400 para gratuito ou plano que não existe")
    void trocarPlanoRecusado() throws Exception {
        String corpo = "{\"plano\":\"%s\"}";
        var semLogin = put("/api/empresas/minha/plano").contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("NORMAL"));
        assertThat(chamar(semLogin).status()).isEqualTo(401);

        String tokenPessoa = sessaoService.criar(criarPessoa("Maria Souza"));
        assertThat(chamar(put("/api/empresas/minha/plano").header("Authorization", bearer(tokenPessoa))
                .contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("NORMAL"))).status()).isEqualTo(403);

        String tokenLoja = sessaoService.criar(criarEmpresa("Loja").getResponsavel());
        Resposta gratuito = chamar(put("/api/empresas/minha/plano").header("Authorization", bearer(tokenLoja))
                .contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("GRATUITO")));
        assertThat(gratuito.status()).isEqualTo(400);
        assertThat(gratuito.erro()).isEqualTo("O plano gratuito só vale no começo. Escolha Normal ou Patrocinado.");
        assertThat(chamar(put("/api/empresas/minha/plano").header("Authorization", bearer(tokenLoja))
                .contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("VIP"))).status()).isEqualTo(400);
        assertThat(chamar(put("/api/empresas/minha/plano").header("Authorization", bearer(tokenLoja))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).erro()).isEqualTo("Escolha um plano");
    }

    @Test
    @DisplayName("pessoa inativa: as avaliações dela continuam aparecendo e contando na média")
    void pessoaInativaMantemAvaliacoes() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Usuario maria = criarPessoa("Maria Souza");
        avaliar(loja, List.of(maria), 4);

        assertThat(trocar("inativar", sessaoService.criar(maria), "{\"senhaAtual\":\"senha-forte-123\"}").status()).isEqualTo(204);

        Resposta perfil = chamar(get("/api/empresas/" + loja.getId()));
        assertThat(perfil.corpo().get("totalAvaliacoes").asLong()).isEqualTo(1);
        assertThat(chamar(get("/api/empresas/" + loja.getId() + "/avaliacoes")).corpo().get("total").asLong()).isEqualTo(1);
        assertThat(usuarios.findById(maria.getId()).orElseThrow().isAtivo()).isFalse();
    }

    @Test
    @DisplayName("inativar: 401 sem login; senha errada dá 400 e a conta continua ativa e logada")
    void inativarRecusado() throws Exception {
        assertThat(trocar("inativar", null, "{\"senhaAtual\":\"senha-forte-123\"}").status()).isEqualTo(401);

        Usuario maria = criarPessoa("Maria Souza");
        String token = sessaoService.criar(maria);
        Resposta errada = trocar("inativar", token, "{\"senhaAtual\":\"nao-e-essa\"}");
        assertThat(errada.status()).isEqualTo(400);
        assertThat(errada.erro()).isEqualTo("A senha atual está incorreta.");
        assertThat(trocar("inativar", token, "{}").erro()).isEqualTo("Informe a senha atual");

        assertThat(sessaoService.usuarioDoToken(token)).isPresent();
        assertThat(usuarios.findById(maria.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    @DisplayName("trocar e-mail: grava minúsculo, devolve o novo e o login passa a ser com ele (vale para empresa também)")
    void trocarEmail() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Usuario dono = loja.getResponsavel();
        String token = sessaoService.criar(dono);

        Resposta r = trocar("email", token, "{\"senhaAtual\":\"senha-forte-123\",\"novoEmail\":\"  Contato@Loja.com \"}");
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("email").asString()).isEqualTo("contato@loja.com");
        assertThat(usuarios.findById(dono.getId()).orElseThrow().getEmail()).isEqualTo("contato@loja.com");
        assertThat(sessaoService.usuarioDoToken(token)).isPresent(); // trocar o e-mail não derruba a sessão

        String login = "{\"email\":\"%s\",\"senha\":\"senha-forte-123\"}";
        assertThat(chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login.formatted(dono.getEmail()))).status()).isEqualTo(401);
        assertThat(chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login.formatted("contato@loja.com"))).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("tipos com nome fixo não aceitam número no lugar do nome (ex.: tipoPerfil 0, tipo de evento 0)")
    void numeroNoLugarDoTipoRecusado() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        Resposta cadastro = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Ana Souza\",\"email\":\"ana-num@teste.com\",\"senha\":\"senha-forte-123\",\"tipoPerfil\":0}"));
        assertThat(cadastro.status()).isEqualTo(400);
        assertThat(usuarios.findByEmail("ana-num@teste.com")).isEmpty();

        Resposta evento = chamar(post("/api/empresas/" + loja.getId() + "/eventos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":0}"));
        assertThat(evento.status()).isEqualTo(400);
        assertThat(chamar(post("/api/empresas/" + loja.getId() + "/eventos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tipo\":\"VISITA\"}")).status()).isEqualTo(204);
    }

    @Test
    @DisplayName("cadastro: nome de pessoa todo em minúsculas ganha as iniciais maiúsculas; com maiúscula, fica como veio")
    void nomeEmMinusculasCapitalizado() throws Exception {
        String corpo = "{\"nome\":\"%s\",\"email\":\"%s\",\"senha\":\"senha-forte-123\",\"tipoPerfil\":\"USUARIO\"}";
        chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("  carla   da silva ", "carla@teste.com")));
        chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("Ronald McDonald", "ronald@teste.com")));
        assertThat(usuarios.findByEmail("carla@teste.com").orElseThrow().getNome()).isEqualTo("Carla da Silva");
        assertThat(usuarios.findByEmail("ronald@teste.com").orElseThrow().getNome()).isEqualTo("Ronald McDonald");
    }

    @Test
    @DisplayName("avaliação: nota quebrada (4.5) ou em texto dá 400 com mensagem clara, e nada é gravado; comentário longo cita \"comentário\"")
    void notaQuebradaRecusada() throws Exception {
        Usuario maria = criarPessoa("Maria Souza");
        Empresa loja = criarEmpresa("Loja Teste");
        String token = sessaoService.criar(maria);
        String rota = "/api/empresas/" + loja.getId() + "/avaliacoes/minha";

        for (String nota : List.of("4.5", "\"cinco\"")) {
            Resposta r = chamar(put(rota).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nota\":" + nota + "}"));
            assertThat(r.status()).as(nota).isEqualTo(400);
            assertThat(r.erro()).as(nota).isEqualTo("A nota deve ser um número inteiro de 1 a 5.");
        }
        assertThat(avaliacoes.count()).isZero();

        Resposta longo = chamar(put(rota).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":4,\"comentario\":\"" + "a".repeat(1001) + "\"}"));
        assertThat(longo.erro()).isEqualTo("O comentário deve ter no máximo 1000 caracteres");

        Resposta inteira = chamar(put(rota).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":4}"));
        assertThat(inteira.status()).isEqualTo(200);
    }

    @Test
    @DisplayName("admin não troca o e-mail pela API (403, vem do ADMIN_EMAIL), mas troca a senha")
    void adminNaoTrocaEmail() throws Exception {
        Usuario admin = usuarios.save(new Usuario("Administrador", "admin@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.ADMIN));
        String token = sessaoService.criar(admin);

        Resposta email = trocar("email", token, "{\"senhaAtual\":\"senha-forte-123\",\"novoEmail\":\"outro@teste.com\"}");
        assertThat(email.status()).isEqualTo(403);
        assertThat(email.erro()).isEqualTo("O e-mail do administrador não pode ser trocado.");
        assertThat(usuarios.findById(admin.getId()).orElseThrow().getEmail()).isEqualTo("admin@teste.com");

        Resposta senha = trocar("senha", token, "{\"senhaAtual\":\"senha-forte-123\",\"novaSenha\":\"outra-senha-456\"}");
        assertThat(senha.status()).isEqualTo(204);
    }

    @Test
    @DisplayName("trocar e-mail: em uso, igual ao atual, inválido ou com senha errada dão 400 e nada muda")
    void trocarEmailRecusado() throws Exception {
        Usuario maria = criarPessoa("Maria Souza");
        Usuario joao = criarPessoa("João Lima");
        String token = sessaoService.criar(maria);
        String corpo = "{\"senhaAtual\":\"%s\",\"novoEmail\":\"%s\"}";

        assertThat(trocar("email", null, corpo.formatted("senha-forte-123", "novo@teste.com")).status()).isEqualTo(401);
        assertThat(trocar("email", token, corpo.formatted("senha-forte-123", joao.getEmail().toUpperCase())).erro()).isEqualTo("Este e-mail já está em uso.");
        assertThat(trocar("email", token, corpo.formatted("senha-forte-123", maria.getEmail())).erro()).isEqualTo("O novo e-mail é igual ao atual.");
        assertThat(trocar("email", token, corpo.formatted("senha-forte-123", "sem-arroba")).erro()).isEqualTo("Forneça um e-mail válido");
        // senha errada vem antes do "em uso": sem a senha não dá para descobrir quais e-mails têm conta
        Resposta errada = trocar("email", token, corpo.formatted("nao-e-essa", joao.getEmail()));
        assertThat(errada.status()).isEqualTo(400);
        assertThat(errada.erro()).isEqualTo("A senha atual está incorreta.");

        assertThat(usuarios.findById(maria.getId()).orElseThrow().getEmail()).isEqualTo(maria.getEmail());
    }

    @Test
    @DisplayName("rota inexistente e método errado respondem no formato {\"erro\"} com o código certo")
    void errosDoSpringNoFormatoPadrao() throws Exception {
        Resposta rota = chamar(get("/api/nao-existe"));
        assertThat(rota.status()).isEqualTo(404);
        assertThat(rota.erro()).isEqualTo("Endereço não encontrado.");

        Resposta metodo = chamar(put("/api/empresas/resumo"));
        assertThat(metodo.status()).isEqualTo(405);
        assertThat(metodo.erro()).isEqualTo("Método não permitido neste endereço.");
    }

    @Test
    @DisplayName("bug corrigido: página absurda dá 400 'Página inválida.' (antes dava 500)")
    void paginaAbsurda() throws Exception {
        Empresa loja = criarEmpresa("Loja");

        Resposta busca = chamar(get("/api/empresas").param("pagina", "50000000").param("tamanho", "50"));
        assertThat(busca.status()).isEqualTo(400);
        assertThat(busca.erro()).isEqualTo("Página inválida.");

        Resposta avaliacoes = chamar(get("/api/empresas/" + loja.getId() + "/avaliacoes").param("pagina", "999999999"));
        assertThat(avaliacoes.status()).isEqualTo(400);
        assertThat(avaliacoes.erro()).isEqualTo("Página inválida.");

        // uma página grande, mas possível, continua respondendo normalmente (vazia)
        Resposta alta = chamar(get("/api/empresas").param("pagina", "1000").param("tamanho", "50"));
        assertThat(alta.status()).isEqualTo(200);
        assertThat(alta.corpo().get("conteudo").size()).isZero();
    }

    @Test
    @DisplayName("vários campos errados: a mensagem principal é a do primeiro campo do formulário")
    void ordemDosErros() throws Exception {
        Resposta r = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"\",\"email\":\"invalido\",\"senha\":\"123\",\"tipoPerfil\":\"USUARIO\"}"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.erro()).isEqualTo("O nome é obrigatório");
    }

    @Test
    @DisplayName("JSON quebrado ou valor impossível: 400 com mensagem amigável")
    void jsonInvalido() throws Exception {
        Resposta quebrado = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("{nome:"));
        assertThat(quebrado.status()).isEqualTo(400);
        assertThat(quebrado.erro()).isEqualTo("Requisição inválida. Verifique os dados enviados.");

        Resposta perfil = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Ana\",\"email\":\"ana@teste.com\",\"senha\":\"12345678\",\"tipoPerfil\":\"ADMIN\"}"));
        assertThat(perfil.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("e-mail repetido (mesmo com maiúsculas): 400 'Este e-mail já está em uso.'")
    void emailRepetido() throws Exception {
        String corpo = "{\"nome\":\"Ana Souza\",\"email\":\"%s\",\"senha\":\"senha-forte-123\",\"tipoPerfil\":\"USUARIO\"}";
        assertThat(chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content(corpo.formatted("ana@teste.com"))).status()).isEqualTo(200);

        Resposta r = chamar(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content(corpo.formatted("ANA@teste.com")));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.erro()).isEqualTo("Este e-mail já está em uso.");
    }

    @Test
    @DisplayName("login: devolve token e dados públicos, nunca a senha")
    void loginNaoExpoeSenha() throws Exception {
        Usuario maria = criarPessoa("Maria");
        Resposta r = chamar(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + maria.getEmail() + "\",\"senha\":\"senha-forte-123\"}"));

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("token").asString()).isNotBlank();
        assertThat(r.corpo().get("tipoPerfil").asString()).isEqualTo("USUARIO");
        assertThat(r.corpo().has("senha")).isFalse();
        assertThat(r.bruta().getContentAsString()).doesNotContain(maria.getSenha());
    }

    // ---------- autenticação e permissões ----------

    @Test
    @DisplayName("rota protegida sem token ou com token falso: 401")
    void semToken() throws Exception {
        Resposta semToken = chamar(get("/api/favoritos"));
        assertThat(semToken.status()).isEqualTo(401);
        assertThat(semToken.erro()).isEqualTo("Faça login para continuar.");

        assertThat(chamar(get("/api/favoritos").header("Authorization", bearer("token-inventado"))).status()).isEqualTo(401);
        assertThat(chamar(get("/api/empresas").param("favoritas", "true")).status()).isEqualTo(401);
    }

    @Test
    @DisplayName("conta de empresa não pode avaliar nem favoritar: 403")
    void empresaSemPermissao() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        String tokenEmpresa = sessaoService.criar(loja.getResponsavel());

        Resposta avaliar = chamar(put("/api/empresas/" + loja.getId() + "/avaliacoes/minha")
                .header("Authorization", bearer(tokenEmpresa))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nota\":5}"));
        assertThat(avaliar.status()).isEqualTo(403);

        Resposta favoritar = chamar(put("/api/favoritos/" + loja.getId()).header("Authorization", bearer(tokenEmpresa)));
        assertThat(favoritar.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("conta de pessoa não acessa 'minha empresa': 403")
    void pessoaSemEmpresa() throws Exception {
        String token = sessaoService.criar(criarPessoa("Maria"));
        assertThat(chamar(get("/api/empresas/minha").header("Authorization", bearer(token))).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("nota fora de 1 a 5: 400")
    void notaInvalida() throws Exception {
        Empresa loja = criarEmpresa("Loja");
        String token = sessaoService.criar(criarPessoa("Maria"));
        Resposta r = chamar(put("/api/empresas/" + loja.getId() + "/avaliacoes/minha")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nota\":6}"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.erro()).isEqualTo("A nota deve ser de 1 a 5");
    }

    // ---------- consultas públicas ----------

    @Test
    @DisplayName("empresa inexistente: 404")
    void empresaInexistente() throws Exception {
        Resposta r = chamar(get("/api/empresas/999999"));
        assertThat(r.status()).isEqualTo(404);
        assertThat(r.erro()).isEqualTo("Empresa não encontrada.");
        assertThat(chamar(get("/api/empresas/999999/avaliacoes")).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("parâmetro com valor impossível: 400 dizendo qual parâmetro")
    void parametroInvalido() throws Exception {
        Resposta r = chamar(get("/api/empresas").param("estado", "XX"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.erro()).isEqualTo("Valor inválido para o parâmetro 'estado'.");

        assertThat(chamar(get("/api/empresas/abc")).status()).isEqualTo(400);
        assertThat(chamar(get("/api/empresas").param("notaMin", "9")).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("perfil público não expõe CNPJ nem e-mail")
    void perfilSemDadosPrivados() throws Exception {
        Empresa loja = criarEmpresa("Loja Pública");
        Resposta r = chamar(get("/api/empresas/" + loja.getId()));

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("nome").asString()).isEqualTo("Loja Pública");
        assertThat(r.corpo().has("cnpj")).isFalse();
        assertThat(r.corpo().has("email")).isFalse();
        assertThat(r.bruta().getContentAsString()).doesNotContain(loja.getCnpj()).doesNotContain(loja.getResponsavel().getEmail());
    }

    @Test
    @DisplayName("opções de filtro: 10 categorias e 3 tipos")
    void opcoes() throws Exception {
        Resposta r = chamar(get("/api/empresas/opcoes"));
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().toString()).contains("\"TECNOLOGIA\"").contains("\"Educação\"");
    }

    @Test
    @DisplayName("tamanho de página é limitado a 50")
    void tamanhoLimitado() throws Exception {
        Resposta r = chamar(get("/api/empresas").param("tamanho", "100000"));
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo().get("tamanho").asInt()).isEqualTo(50);
    }

    // ---------- CORS ----------

    @Test
    @DisplayName("CORS: o front (localhost:5500) é aceito; outro site é recusado")
    void cors() throws Exception {
        MockHttpServletResponse permitido = mvc.perform(options("/api/empresas")
                .header("Origin", "http://localhost:5500")
                .header("Access-Control-Request-Method", "GET")).andReturn().getResponse();
        assertThat(permitido.getStatus()).isEqualTo(200);
        assertThat(permitido.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:5500");

        MockHttpServletResponse negado = mvc.perform(options("/api/empresas")
                .header("Origin", "https://site-malicioso.com")
                .header("Access-Control-Request-Method", "GET")).andReturn().getResponse();
        assertThat(negado.getStatus()).isEqualTo(403);
        assertThat(negado.getHeader("Access-Control-Allow-Origin")).isNull();
    }
}
