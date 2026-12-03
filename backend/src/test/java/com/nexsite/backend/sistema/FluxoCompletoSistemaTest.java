package com.nexsite.backend.sistema;

import com.nexsite.backend.integracao.TesteComBanco;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.util.CnpjsDeTeste;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TESTE DE SISTEMA (fim a fim).
 *
 * Sobe o back-end inteiro num servidor de verdade (Tomcat numa porta aleatória, PostgreSQL nexsite_test)
 * e faz pedidos HTTP pela rede, do mesmo jeito que o front-end (frontend/js) faz.
 * Nada é simulado: passa por controllers, validação, serviços, banco, sessões e limite de tentativas.
 *
 * Roteiro: uma empresa se cadastra e edita o anúncio; uma pessoa se cadastra, busca, abre o perfil,
 * favorita e avalia; o ranking e os filtros refletem isso; a pessoa sai e o token deixa de valer;
 * por fim, quem erra a senha várias vezes é bloqueado.
 *
 * No relatório, o roteiro aparece em 17 etapas com nome (um teste para cada). Elas rodam em ordem;
 * se uma falha, as seguintes são puladas, para o relatório mostrar exatamente onde quebrou.
 */
@DisplayName("Sistema: fluxo completo pela API HTTP")
class FluxoCompletoSistemaTest extends TesteComBanco {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SENHA = "senha-forte-123";

    @Autowired
    private Environment ambiente;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private String api;

    @BeforeEach
    void endereco() {
        api = "http://localhost:" + ambiente.getProperty("local.server.port") + "/api";
    }

    // ---------- cliente HTTP mínimo (o mesmo papel do front-end) ----------

    private record Resposta(int status, JsonNode corpo, HttpResponse<String> bruta) {
        String texto(String campo) { return corpo.get(campo).asString(); }
        String erro() { return texto("erro"); }
    }

    private Resposta enviar(String metodo, String caminho, String token, Object corpo) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(api + caminho))
                .header("Accept", "application/json");
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        if (corpo != null) {
            pedido.header("Content-Type", "application/json")
                    .method(metodo, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(corpo)));
        } else {
            pedido.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> r = http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
        return new Resposta(r.statusCode(), r.body().isBlank() ? null : JSON.readTree(r.body()), r);
    }

    private Resposta get(String caminho) throws Exception { return enviar("GET", caminho, null, null); }
    private Resposta get(String caminho, String token) throws Exception { return enviar("GET", caminho, token, null); }

    private static List<String> nomes(Resposta pagina) {
        List<String> nomes = new ArrayList<>();
        pagina.corpo().get("conteudo").forEach(e -> nomes.add(e.get("nome").asString()));
        return nomes;
    }

    private Map<String, Object> cadastroEmpresa(String nome, String email, String cnpj, String precoMin) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", nome);
        m.put("email", email);
        m.put("senha", SENHA);
        m.put("tipoPerfil", "EMPRESA");
        m.put("cnpj", cnpj);
        m.put("categorias", List.of("TECNOLOGIA", "DESIGN"));
        m.put("tipoEmpresa", "PRESTADORA_SERVICOS");
        m.put("estado", "GO");
        m.put("cidade", "Goiânia");
        m.put("precoMin", precoMin);
        m.put("precoMax", "3000.00");
        m.put("descricao", "Criação de sites e sistemas");
        m.put("site", "www.exemplo-dev.com.br");
        m.put("telefone", "(62) 99999-8888");
        return m;
    }

    private static Map<String, Object> cadastroPessoa(String nome, String email) {
        return Map.of("nome", nome, "email", email, "senha", SENHA, "tipoPerfil", "USUARIO");
    }

    private String login(String email) throws Exception {
        Resposta r = enviar("POST", "/auth/login", null, Map.of("email", email, "senha", SENHA));
        assertThat(r.status()).as("login de %s", email).isEqualTo(200);
        return r.texto("token");
    }

    // ---------- etapas ----------

    // O que uma etapa deixa para as seguintes (o roteiro é um só, do começo ao fim)
    private String cnpj;
    private long idEmpresa;
    private long idConcorrente;
    private String tokenEmpresa;
    private String tokenAna;
    private String tokenBruno;
    private String tokenReentrada;
    private String tokenAdmin;

    /** Nome da primeira etapa que falhou; as seguintes são puladas, para o relatório apontar onde quebrou. */
    private String etapaQueFalhou;

    private DynamicTest etapa(String nome, Executable corpo) {
        return DynamicTest.dynamicTest(nome, () -> {
            Assumptions.assumeTrue(etapaQueFalhou == null,
                    () -> "Pulada: a etapa \"" + etapaQueFalhou + "\" falhou antes.");
            try {
                corpo.execute();
            } catch (Throwable falha) {
                etapaQueFalhou = nome;
                throw falha;
            }
        });
    }

    /**
     * Um roteiro só, mostrado no relatório etapa por etapa. O banco é limpo uma vez, antes da primeira
     * (o @BeforeEach roda uma vez para o @TestFactory), e as etapas rodam em ordem, cada uma usando o que as anteriores criaram.
     */
    @TestFactory
    @DisplayName("Etapa") // no relatório: "Etapa 1. Site vazio", "Etapa 2. Empresa se cadastra..."
    List<DynamicTest> fluxoCompleto() {
        return List.of(

        etapa("1. Site vazio", () -> {
            assertThat(get("/empresas/resumo").corpo().get("total").asLong()).isZero();
        }),

        etapa("2. Empresa se cadastra (CNPJ repetido ou inválido é barrado)", () -> {
            cnpj = CnpjsDeTeste.gerar(424242);
            Resposta cadastro = enviar("POST", "/auth/cadastro", null,
                    cadastroEmpresa("Dev Goiás", "contato@devgoias.com", cnpj, "500.00"));
            assertThat(cadastro.status()).isEqualTo(200);
            assertThat(cadastro.texto("mensagem")).isEqualTo("Conta criada com sucesso!");

            // CNPJ repetido é barrado
            Resposta cnpjRepetido = enviar("POST", "/auth/cadastro", null,
                    cadastroEmpresa("Cópia", "copia@devgoias.com", cnpj, "500.00"));
            assertThat(cnpjRepetido.status()).isEqualTo(400);
            assertThat(cnpjRepetido.erro()).isEqualTo("Este CNPJ já está cadastrado.");

            // CNPJ com dígito errado é barrado
            Resposta cnpjInvalido = enviar("POST", "/auth/cadastro", null,
                    cadastroEmpresa("Errada", "errada@devgoias.com", "11.222.333/0001-82", "500.00"));
            assertThat(cnpjInvalido.status()).isEqualTo(400);
            assertThat(cnpjInvalido.erro()).isEqualTo("CNPJ inválido. Confira os números digitados.");
        }),

        etapa("3. Empresa entra e edita o anúncio (o CNPJ não muda)", () -> {
            tokenEmpresa = login("CONTATO@devgoias.com"); // e-mail não diferencia maiúsculas
            Resposta minha = get("/empresas/minha", tokenEmpresa);
            assertThat(minha.status()).isEqualTo(200);
            assertThat(minha.texto("cnpj")).isEqualTo(cnpj);
            assertThat(minha.texto("site")).isEqualTo("https://www.exemplo-dev.com.br");
            idEmpresa = minha.corpo().get("id").asLong();
            // empresa nova começa no plano gratuito de 30 dias, já aparecendo no site
            assertThat(minha.texto("plano")).isEqualTo("GRATUITO");
            assertThat(minha.corpo().get("noSite").asBoolean()).isTrue();
            java.time.Instant gratisAte = java.time.Instant.parse(minha.texto("gratisAte"));
            assertThat(java.time.Duration.between(java.time.Instant.now(), gratisAte).toDays()).isBetween(29L, 30L);

            Map<String, Object> edicao = new LinkedHashMap<>();
            edicao.put("nome", "Dev Goiás Sistemas");
            edicao.put("cnpj", CnpjsDeTeste.gerar(1)); // deve ser ignorado
            edicao.put("categorias", List.of("TECNOLOGIA", "EDUCACAO"));
            edicao.put("tipoEmpresa", "PRESTADORA_SERVICOS");
            edicao.put("estado", "GO");
            edicao.put("cidade", "Goiânia");
            edicao.put("precoMin", "400.00");
            edicao.put("precoMax", "2500.00");
            edicao.put("descricao", "Sites, sistemas e cursos de programação");
            edicao.put("site", "https://devgoias.com.br");
            edicao.put("telefone", "62 3333-4444");
            Resposta editada = enviar("PUT", "/empresas/minha", tokenEmpresa, edicao);
            assertThat(editada.status()).isEqualTo(200);
            assertThat(editada.texto("nome")).isEqualTo("Dev Goiás Sistemas");
            assertThat(editada.texto("cnpj")).isEqualTo(cnpj);
            assertThat(editada.texto("telefone")).isEqualTo("6233334444");

            // edição inválida não muda nada
            edicao.put("precoMax", "1.00");
            Resposta edicaoInvalida = enviar("PUT", "/empresas/minha", tokenEmpresa, edicao);
            assertThat(edicaoInvalida.status()).isEqualTo(400);
            assertThat(edicaoInvalida.erro()).isEqualTo("O preço máximo não pode ser menor que o mínimo.");
            assertThat(get("/empresas/" + idEmpresa).corpo().get("precoMax").asDouble()).isEqualTo(2500.0);
        }),

        etapa("4. Uma concorrente também se anuncia", () -> {
            assertThat(enviar("POST", "/auth/cadastro", null,
                    cadastroEmpresa("Code Center", "oi@codecenter.com", CnpjsDeTeste.gerar(434343), "100.00")).status()).isEqualTo(200);
            assertThat(get("/empresas/resumo").corpo().get("total").asLong()).isEqualTo(2);
        }),

        etapa("5. Pessoas se cadastram e entram", () -> {
            assertThat(enviar("POST", "/auth/cadastro", null, cadastroPessoa("Ana Souza", "ana@teste.com")).status()).isEqualTo(200);
            assertThat(enviar("POST", "/auth/cadastro", null, cadastroPessoa("Bruno Lima", "bruno@teste.com")).status()).isEqualTo(200);
            tokenAna = login("ana@teste.com");
            tokenBruno = login("bruno@teste.com");
        }),

        etapa("6. Ana busca, filtra e abre o perfil", () -> {
            Resposta busca = get("/empresas?q=cursos%20goi%C3%A2nia"); // "cursos goiânia": as duas palavras precisam aparecer
            assertThat(busca.status()).isEqualTo(200);
            assertThat(nomes(busca)).containsExactly("Dev Goiás Sistemas");

            assertThat(nomes(get("/empresas?categorias=EDUCACAO"))).containsExactly("Dev Goiás Sistemas");
            assertThat(nomes(get("/empresas?categorias=DESIGN"))).containsExactly("Code Center");

            Resposta perfil = get("/empresas/" + idEmpresa);
            assertThat(perfil.status()).isEqualTo(200);
            assertThat(perfil.texto("site")).isEqualTo("https://devgoias.com.br");
            assertThat(perfil.corpo().has("cnpj")).isFalse();
            assertThat(perfil.corpo().get("notaMedia").isNull()).isTrue();
        }),

        etapa("7. Ana favorita a empresa", () -> {
            assertThat(enviar("PUT", "/favoritos/" + idEmpresa, tokenAna, null).status()).isEqualTo(204);
            assertThat(enviar("PUT", "/favoritos/" + idEmpresa, tokenAna, null).status()).isEqualTo(204); // repetir não é erro
            assertThat(get("/favoritos", tokenAna).corpo().get("ids").toString()).isEqualTo("[" + idEmpresa + "]");
            assertThat(nomes(get("/empresas?favoritas=true", tokenAna))).containsExactly("Dev Goiás Sistemas");
            assertThat(nomes(get("/empresas?favoritas=true", tokenBruno))).isEmpty();
        }),

        etapa("8. Ana e Bruno avaliam (a empresa não pode avaliar)", () -> {
            idConcorrente = get("/empresas?q=code").corpo().get("conteudo").get(0).get("id").asLong();

            Resposta avaliacaoAna = enviar("PUT", "/empresas/" + idEmpresa + "/avaliacoes/minha", tokenAna,
                    Map.of("nota", 4, "comentario", "  Bom atendimento  "));
            assertThat(avaliacaoAna.status()).isEqualTo(200);
            assertThat(avaliacaoAna.texto("autor")).isEqualTo("Ana S.");        // nome abreviado
            assertThat(avaliacaoAna.texto("comentario")).isEqualTo("Bom atendimento");

            // Ana muda de ideia: a avaliação é atualizada, não duplicada
            Resposta reavaliacao = enviar("PUT", "/empresas/" + idEmpresa + "/avaliacoes/minha", tokenAna,
                    Map.of("nota", 5, "comentario", "Excelente!"));
            assertThat(reavaliacao.corpo().get("editada").asBoolean()).isTrue();
            assertThat(get("/empresas/" + idEmpresa + "/avaliacoes/minha", tokenAna).corpo().get("nota").asInt()).isEqualTo(5);

            assertThat(enviar("PUT", "/empresas/" + idEmpresa + "/avaliacoes/minha", tokenBruno, Map.of("nota", 4)).status()).isEqualTo(200);
            assertThat(enviar("PUT", "/empresas/" + idConcorrente + "/avaliacoes/minha", tokenBruno, Map.of("nota", 3)).status()).isEqualTo(200);

            // "Minha conta": o Bruno vê as duas avaliações que fez, a mais nova primeiro
            Resposta minhasBruno = get("/avaliacoes/minhas", tokenBruno);
            assertThat(minhasBruno.status()).isEqualTo(200);
            assertThat(minhasBruno.corpo().get("totalElementos").asLong()).isEqualTo(2);
            assertThat(minhasBruno.corpo().get("conteudo").get(0).get("empresaId").asLong()).isEqualTo(idConcorrente);

            Resposta lista = get("/empresas/" + idEmpresa + "/avaliacoes");
            assertThat(lista.corpo().get("total").asLong()).isEqualTo(2);
            assertThat(lista.corpo().get("notaMedia").asDouble()).isEqualTo(4.5);
            assertThat(lista.corpo().toString()).doesNotContain("ana@teste.com");

            // a empresa não pode avaliar a si mesma nem ninguém
            assertThat(enviar("PUT", "/empresas/" + idEmpresa + "/avaliacoes/minha", tokenEmpresa, Map.of("nota", 5)).status()).isEqualTo(403);
        }),

        etapa("9. Ranking e filtro por nota refletem as avaliações", () -> {
            assertThat(nomes(get("/empresas?ordem=melhores"))).containsExactly("Dev Goiás Sistemas", "Code Center");
            assertThat(nomes(get("/empresas?notaMin=4"))).containsExactly("Dev Goiás Sistemas");
            assertThat(nomes(get("/empresas?notaMin=3&ordem=nome"))).containsExactly("Code Center", "Dev Goiás Sistemas");
        }),

        etapa("10. Ana exclui a avaliação e desfavorita", () -> {
            assertThat(enviar("DELETE", "/empresas/" + idEmpresa + "/avaliacoes/minha", tokenAna, null).status()).isEqualTo(204);
            assertThat(get("/empresas/" + idEmpresa + "/avaliacoes/minha", tokenAna).status()).isEqualTo(204);
            assertThat(get("/empresas/" + idEmpresa).corpo().get("totalAvaliacoes").asLong()).isEqualTo(1);
            assertThat(enviar("DELETE", "/favoritos/" + idEmpresa, tokenAna, null).status()).isEqualTo(204);
            assertThat(nomes(get("/empresas?favoritas=true", tokenAna))).isEmpty();
        }),

        etapa("11. Logout: o token antigo deixa de valer", () -> {
            assertThat(enviar("POST", "/auth/logout", tokenAna, null).status()).isEqualTo(204);
            Resposta depoisDoLogout = get("/favoritos", tokenAna);
            assertThat(depoisDoLogout.status()).isEqualTo(401);
            assertThat(depoisDoLogout.erro()).isEqualTo("Faça login para continuar.");
            assertThat(get("/favoritos", tokenBruno).status()).isEqualTo(200); // a sessão do Bruno continua
        }),

        etapa("12. A empresa troca a senha e o e-mail; a sessão de outro aparelho cai", () -> {
            String tokenOutroAparelho = login("contato@devgoias.com");
            Resposta senhaErrada = enviar("PUT", "/conta/senha", tokenEmpresa, Map.of("senhaAtual", "nao-e-essa", "novaSenha", "nova-senha-789"));
            assertThat(senhaErrada.status()).isEqualTo(400);
            assertThat(senhaErrada.erro()).isEqualTo("A senha atual está incorreta.");

            assertThat(enviar("PUT", "/conta/senha", tokenEmpresa, Map.of("senhaAtual", SENHA, "novaSenha", "nova-senha-789")).status()).isEqualTo(204);
            assertThat(get("/empresas/minha", tokenEmpresa).status()).isEqualTo(200);        // quem trocou continua logado
            assertThat(get("/empresas/minha", tokenOutroAparelho).status()).isEqualTo(401);  // o outro aparelho precisa entrar de novo

            Resposta novoEmail = enviar("PUT", "/conta/email", tokenEmpresa, Map.of("senhaAtual", "nova-senha-789", "novoEmail", "Vendas@DevGoias.com"));
            assertThat(novoEmail.status()).isEqualTo(200);
            assertThat(novoEmail.texto("email")).isEqualTo("vendas@devgoias.com");

            assertThat(enviar("POST", "/auth/login", null, Map.of("email", "contato@devgoias.com", "senha", "nova-senha-789")).status()).isEqualTo(401);
            assertThat(enviar("POST", "/auth/login", null, Map.of("email", "vendas@devgoias.com", "senha", SENHA)).status()).isEqualTo(401);
            assertThat(enviar("POST", "/auth/login", null, Map.of("email", "vendas@devgoias.com", "senha", "nova-senha-789")).status()).isEqualTo(200);
        }),

        etapa("13. A empresa inativa a conta e some do site; entrar de novo traz tudo de volta", () -> {
            assertThat(enviar("PUT", "/conta/inativar", tokenEmpresa, Map.of("senhaAtual", "nova-senha-789")).status()).isEqualTo(204);
            assertThat(get("/empresas/minha", tokenEmpresa).status()).isEqualTo(401);
            assertThat(get("/empresas/" + idEmpresa).status()).isEqualTo(404);
            assertThat(nomes(get("/empresas?q=goias"))).doesNotContain("Dev Goiás Sistemas");

            Resposta reentrada = enviar("POST", "/auth/login", null, Map.of("email", "vendas@devgoias.com", "senha", "nova-senha-789"));
            assertThat(reentrada.status()).isEqualTo(200);
            assertThat(reentrada.corpo().get("reativada").asBoolean()).isTrue();
            assertThat(get("/empresas/" + idEmpresa).status()).isEqualTo(200);
            assertThat(nomes(get("/empresas?q=goias"))).contains("Dev Goiás Sistemas");
            tokenReentrada = reentrada.texto("token");
        }),

        etapa("14. A empresa vira Patrocinada e passa para o topo da busca", () -> {
            Resposta patrocinado = enviar("PUT", "/empresas/minha/plano", tokenReentrada, Map.of("plano", "PATROCINADO"));
            assertThat(patrocinado.status()).isEqualTo(200);
            assertThat(patrocinado.texto("plano")).isEqualTo("PATROCINADO");
            Resposta topo = get("/empresas");
            assertThat(nomes(topo).get(0)).isEqualTo("Dev Goiás Sistemas");
            assertThat(topo.corpo().get("conteudo").get(0).get("patrocinada").asBoolean()).isTrue();
        }),

        etapa("15. A empresa denuncia uma avaliação; o admin vê a denúncia e oculta a avaliação", () -> {
            usuarios.save(new Usuario("Administrador", "admin@nexsite.com", encoder.encode(SENHA), TipoPerfil.ADMIN));
            tokenAdmin = login("admin@nexsite.com");
            long idAvaliacaoBruno = get("/empresas/" + idEmpresa + "/avaliacoes").corpo().get("conteudo").get(0).get("id").asLong();
            Resposta denuncia = enviar("POST", "/avaliacoes/" + idAvaliacaoBruno + "/denuncias", tokenReentrada,
                    Map.of("motivo", "FALSA", "detalhe", "Nunca foi nosso cliente"));
            assertThat(denuncia.status()).isEqualTo(204);
            assertThat(get("/admin/denuncias", tokenReentrada).status()).isEqualTo(403);

            Resposta fila = get("/admin/denuncias", tokenAdmin);
            assertThat(fila.status()).isEqualTo(200);
            JsonNode denunciada = fila.corpo().get("conteudo").get(0);
            assertThat(denunciada.get("avaliacao").get("id").asLong()).isEqualTo(idAvaliacaoBruno);
            assertThat(denunciada.get("denuncias").get(0).get("motivoRotulo").asString()).isEqualTo("Falsa ou enganosa");

            assertThat(enviar("PUT", "/admin/avaliacoes/" + idAvaliacaoBruno + "/oculta", tokenAdmin, Map.of("oculta", true)).status()).isEqualTo(200);
            assertThat(get("/empresas/" + idEmpresa).corpo().get("totalAvaliacoes").asLong()).isZero();
            assertThat(get("/admin/denuncias", tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        }),

        etapa("16. Bruno denuncia a empresa; o admin confere e encerra a denúncia", () -> {
            String tokenBrunoNovo = login("bruno@teste.com");
            Resposta denunciaEmpresa = enviar("POST", "/empresas/" + idEmpresa + "/denuncias", tokenBrunoNovo,
                    Map.of("motivo", "CATEGORIA", "detalhe", "Não é de tecnologia"));
            assertThat(denunciaEmpresa.status()).isEqualTo(204);
            assertThat(enviar("POST", "/empresas/" + idEmpresa + "/denuncias", tokenBrunoNovo, Map.of("motivo", "NOME")).status()).isEqualTo(400);

            JsonNode empresaDenunciada = get("/admin/denuncias-empresas", tokenAdmin).corpo().get("conteudo").get(0);
            assertThat(empresaDenunciada.get("empresa").get("id").asLong()).isEqualTo(idEmpresa);
            assertThat(empresaDenunciada.get("denuncias").get(0).get("motivoRotulo").asString()).isEqualTo("Categoria ou tipo errado");
            assertThat(enviar("PUT", "/admin/empresas/" + idEmpresa + "/denuncias/encerrar", tokenAdmin, null).status()).isEqualTo(200);
            assertThat(get("/admin/denuncias-empresas", tokenAdmin).corpo().get("totalElementos").asLong()).isZero();
        }),

        etapa("17. Quem erra a senha 5 vezes é bloqueado (429), até com a senha certa", () -> {
            for (int i = 1; i <= 5; i++) {
                Resposta errada = enviar("POST", "/auth/login", null, Map.of("email", "bruno@teste.com", "senha", "senha-errada-" + i));
                assertThat(errada.status()).as("tentativa %d", i).isEqualTo(401);
                assertThat(errada.erro()).isEqualTo("E-mail ou senha incorretos.");
            }
            Resposta bloqueado = enviar("POST", "/auth/login", null, Map.of("email", "bruno@teste.com", "senha", SENHA));
            assertThat(bloqueado.status()).isEqualTo(429);
            assertThat(bloqueado.erro()).startsWith("Muitas tentativas de login.");
            assertThat(bloqueado.bruta().headers().firstValue("Retry-After")).isPresent();

            // as outras contas continuam entrando normalmente
            assertThat(login("ana@teste.com")).isNotBlank();
        })
        );
    }
}
