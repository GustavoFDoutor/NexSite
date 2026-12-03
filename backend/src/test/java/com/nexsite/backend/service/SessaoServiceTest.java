package com.nexsite.backend.service;

import com.nexsite.backend.exception.NaoAutenticadoException;
import com.nexsite.backend.model.Sessao;
import com.nexsite.backend.model.Usuario;
import com.nexsite.backend.repository.SessaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitário das sessões por token (repositório simulado com Mockito). */
@DisplayName("Unitário: SessaoService")
@ExtendWith(MockitoExtension.class)
class SessaoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-01-01T12:00:00Z");

    @Mock
    private SessaoRepository repositorio;

    private SessaoService servico;
    private final Usuario maria = Contas.pessoa(1);

    @BeforeEach
    void preparar() {
        servico = new SessaoService(repositorio, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("criar: guarda só o hash do token, com validade de 30 dias")
    void criarGuardaSoOHash() {
        String token = servico.criar(maria);

        ArgumentCaptor<Sessao> salva = ArgumentCaptor.forClass(Sessao.class);
        verify(repositorio).save(salva.capture());
        verify(repositorio).apagarExpiradas(AGORA);

        Sessao sessao = salva.getValue();
        assertThat(sessao.getTokenHash()).isEqualTo(SessaoService.hash(token)).isNotEqualTo(token).hasSize(64);
        assertThat(sessao.getUsuario()).isSameAs(maria);
        assertThat(sessao.getExpiraEm()).isEqualTo(AGORA.plus(Duration.ofDays(30)));
        assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+"); // 256 bits em Base64 URL, sem "="
    }

    @Test
    @DisplayName("criar: cada login gera um token diferente")
    void tokensSaoUnicos() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 100; i++) tokens.add(servico.criar(maria));
        assertThat(tokens).hasSize(100);
    }

    @Test
    @DisplayName("token válido e dentro da validade devolve o usuário")
    void tokenValido() {
        when(repositorio.buscarPorHash(SessaoService.hash("abc")))
                .thenReturn(Optional.of(new Sessao("h", maria, AGORA, AGORA.plusSeconds(1))));
        assertThat(servico.usuarioDoToken("abc")).contains(maria);
    }

    @Test
    @DisplayName("token expirado não autentica")
    void tokenExpirado() {
        when(repositorio.buscarPorHash(anyString()))
                .thenReturn(Optional.of(new Sessao("h", maria, AGORA.minus(Duration.ofDays(30)), AGORA)));
        assertThat(servico.usuarioDoToken("abc")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("token vazio nem consulta o banco")
    void tokenVazio(String token) {
        assertThat(servico.usuarioDoToken(token)).isEmpty();
        verify(repositorio, never()).buscarPorHash(any());
    }

    @Test
    @DisplayName("token gigante (lixo) é descartado sem consultar o banco")
    void tokenGigante() {
        assertThat(servico.usuarioDoToken("a".repeat(201))).isEmpty();
        servico.encerrar("a".repeat(201));
        verify(repositorio, never()).buscarPorHash(any());
        verify(repositorio, never()).apagarPorHash(any());
    }

    @Test
    @DisplayName("exigirUsuario sem token válido lança 401 (NaoAutenticadoException)")
    void exigirUsuarioSemToken() {
        assertThatThrownBy(() -> servico.exigirUsuario(null)).isInstanceOf(NaoAutenticadoException.class);
        assertThatThrownBy(() -> servico.exigirUsuario("Basic abc")).isInstanceOf(NaoAutenticadoException.class);
    }

    @Test
    @DisplayName("encerrar apaga a sessão pelo hash")
    void encerrar() {
        servico.encerrar("abc");
        verify(repositorio).apagarPorHash(SessaoService.hash("abc"));
    }

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource(value = {
            "Bearer abc123,  abc123",
            "bearer abc123,  abc123",
            "BEARER   abc123  , abc123",
            "Bearer ,        NULO",
            "Basic abc123,   NULO",
            "abc123,         NULO"
    }, nullValues = "NULO")
    void extrairToken(String cabecalho, String esperado) {
        assertThat(SessaoService.extrairToken(cabecalho)).isEqualTo(esperado);
    }

    @Test
    void extrairTokenDeCabecalhoNulo() {
        assertThat(SessaoService.extrairToken(null)).isNull();
    }

    @Test
    @DisplayName("hash é SHA-256 em hexadecimal e sempre igual para o mesmo token")
    void hash() {
        // SHA-256("abc"), valor conhecido
        assertThat(SessaoService.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(SessaoService.hash("abc")).isEqualTo(SessaoService.hash("abc"));
        assertThat(SessaoService.hash("abd")).isNotEqualTo(SessaoService.hash("abc"));
    }
}
