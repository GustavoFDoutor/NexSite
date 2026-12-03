package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Avaliacao;
import com.nexsite.backend.model.Categoria;
import com.nexsite.backend.model.Empresa;
import com.nexsite.backend.model.Estado;
import com.nexsite.backend.model.Favorito;
import com.nexsite.backend.model.TipoEmpresa;
import com.nexsite.backend.model.TipoPerfil;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.AvaliacaoRepository;
import com.nexsite.backend.repository.EmpresaRepository;
import com.nexsite.backend.repository.FavoritoRepository;
import com.nexsite.backend.repository.UsuarioRepository;
import com.nexsite.backend.util.CnpjsDeTeste;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base dos testes de integração e de sistema: sobe a aplicação inteira (Spring + PostgreSQL)
 * numa porta aleatória, usando o perfil "test" (banco nexsite_test; ver application-test.properties).
 *
 * Antes de cada teste, as tabelas são esvaziadas, então cada teste começa do zero.
 * TRAVA DE SEGURANÇA: se o banco não terminar em "_test", o teste para antes de apagar qualquer coisa.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class TesteComBanco {

    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    @Autowired protected DataSource dataSource;
    @Autowired protected UsuarioRepository usuarios;
    @Autowired protected EmpresaRepository empresas;
    @Autowired protected AvaliacaoRepository avaliacoes;
    @Autowired protected FavoritoRepository favoritos;
    @Autowired protected PasswordEncoder encoder;

    @BeforeEach
    void limparBanco() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            String url = c.getMetaData().getURL();
            assertThat(url)
                    .as("Os testes só podem rodar num banco de TESTE (o nome deve terminar em _test). URL atual: %s", url)
                    .matches(".*_test(\\?.*)?$");
        }
        new JdbcTemplate(dataSource).execute(
                "TRUNCATE metricas_empresa, denuncias, denuncias_empresa, fotos_empresa, avaliacoes, favoritos, sessoes, empresa_categorias_adicionais, empresas, usuarios RESTART IDENTITY CASCADE");
    }

    // ---------- dados de teste ----------

    protected static int proximo() {
        return SEQUENCIA.incrementAndGet();
    }

    protected Usuario criarPessoa(String nome) {
        int n = proximo();
        return usuarios.save(new Usuario(nome, "pessoa" + n + "@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.USUARIO));
    }

    /** Várias pessoas de uma vez (para dar várias avaliações a uma empresa: é uma por pessoa). */
    protected List<Usuario> criarPessoas(int quantidade) {
        List<Usuario> lista = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) lista.add(criarPessoa("Pessoa " + i + " Teste"));
        return lista;
    }

    protected Empresa criarEmpresa(String nome, List<Categoria> categorias, TipoEmpresa tipo, Estado estado, String cidade,
                                   String precoMin, String precoMax, String descricao) {
        int n = proximo();
        Usuario dono = usuarios.save(new Usuario(nome, "empresa" + n + "@teste.com", encoder.encode("senha-forte-123"), TipoPerfil.EMPRESA));
        Empresa e = new Empresa(CnpjsDeTeste.gerar(n), dono);
        e.setCategorias(categorias);
        e.setTipo(tipo);
        e.setEstado(estado);
        e.setCidade(cidade);
        e.setPrecoMin(new BigDecimal(precoMin));
        e.setPrecoMax(new BigDecimal(precoMax));
        e.setDescricao(descricao);
        return empresas.save(e);
    }

    protected Empresa criarEmpresa(String nome) {
        return criarEmpresa(nome, List.of(Categoria.OUTROS), TipoEmpresa.LOJA, Estado.GO, "Goiânia", "10.00", "100.00", null);
    }

    /** Dá as notas à empresa, cada uma de uma pessoa diferente da lista. */
    protected void avaliar(Empresa empresa, List<Usuario> autores, int... notas) {
        for (int i = 0; i < notas.length; i++) {
            avaliacoes.save(new Avaliacao(empresa, autores.get(i), notas[i], null));
        }
    }

    protected void favoritar(Usuario usuario, Empresa empresa) {
        favoritos.save(new Favorito(usuario, empresa));
    }
}
