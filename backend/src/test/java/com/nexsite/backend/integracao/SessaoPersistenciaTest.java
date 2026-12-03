package com.nexsite.backend.integracao;

import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.service.SessaoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Integração: sessões gravadas no PostgreSQL de verdade. */
@DisplayName("Integração: sessões no banco")
class SessaoPersistenciaTest extends TesteComBanco {

    @Autowired
    private SessaoService sessaoService;

    @Test
    @DisplayName("o banco guarda só o hash do token; o token funciona até o logout")
    void ciclo() {
        Usuario maria = criarPessoa("Maria");
        String token = sessaoService.criar(maria);

        List<String> hashes = new JdbcTemplate(dataSource).queryForList("select token_hash from sessoes", String.class);
        assertThat(hashes).hasSize(1);
        assertThat(hashes.get(0)).hasSize(64).isNotEqualTo(token).doesNotContain(token);

        assertThat(sessaoService.usuarioDoToken(token)).map(Usuario::getId).contains(maria.getId());

        sessaoService.encerrar(token);
        assertThat(sessaoService.usuarioDoToken(token)).isEmpty();
        assertThat(new JdbcTemplate(dataSource).queryForObject("select count(*) from sessoes", Long.class)).isZero();
    }

    @Test
    @DisplayName("sessões vencidas são apagadas no próximo login")
    void faxinaDeSessoesVencidas() {
        Usuario maria = criarPessoa("Maria");
        sessaoService.criar(maria);
        new JdbcTemplate(dataSource).update("update sessoes set expira_em = now() - interval '1 day'");

        sessaoService.criar(maria);

        assertThat(new JdbcTemplate(dataSource).queryForObject("select count(*) from sessoes", Long.class)).isEqualTo(1);
    }
}
