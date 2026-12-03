package com.nexsite.backend.service;

import com.nexsite.backend.exception.MuitasTentativasException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Teste unitário do limite de tentativas de login, com um relógio controlado (sem esperar de verdade). */
@DisplayName("Unitário: LoginAttemptService")
class LoginAttemptServiceTest {

    private static final String IP = "10.0.0.1";
    private static final String EMAIL = "maria@exemplo.com";

    /** Relógio que só anda quando o teste manda. */
    static final class RelogioFalso extends Clock {
        private Instant agora = Instant.parse("2026-01-01T12:00:00Z");
        void avancar(Duration d) { agora = agora.plus(d); }
        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private RelogioFalso relogio;
    private LoginAttemptService servico;

    @BeforeEach
    void preparar() {
        relogio = new RelogioFalso();
        servico = new LoginAttemptService(relogio);
    }

    private void errar(String ip, String email, int vezes) {
        for (int i = 0; i < vezes; i++) servico.registrarFalha(ip, email);
    }

    @Test
    @DisplayName("4 erros ainda deixam tentar; o 5º bloqueia o par IP + e-mail")
    void bloqueiaNaQuintaFalha() {
        errar(IP, EMAIL, LoginAttemptService.MAX_FALHAS_POR_EMAIL - 1);
        assertThatCode(() -> servico.verificarBloqueio(IP, EMAIL)).doesNotThrowAnyException();

        servico.registrarFalha(IP, EMAIL);
        assertThatThrownBy(() -> servico.verificarBloqueio(IP, EMAIL))
                .isInstanceOf(MuitasTentativasException.class)
                .hasMessage("Muitas tentativas de login. Tente novamente em 15 minutos.")
                .satisfies(e -> assertThat(((MuitasTentativasException) e).getSegundos()).isEqualTo(15 * 60));
    }

    @Test
    @DisplayName("o bloqueio de um e-mail não afeta o mesmo e-mail vindo de outro IP")
    void bloqueioEhPorIpEEmail() {
        errar(IP, EMAIL, 5);
        assertThatCode(() -> servico.verificarBloqueio("10.0.0.2", EMAIL)).doesNotThrowAnyException();
        assertThatCode(() -> servico.verificarBloqueio(IP, "outra@exemplo.com")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("o bloqueio acaba depois de 15 minutos")
    void bloqueioExpira() {
        errar(IP, EMAIL, 5);
        relogio.avancar(Duration.ofMinutes(14).plusSeconds(59));
        assertThatThrownBy(() -> servico.verificarBloqueio(IP, EMAIL))
                .isInstanceOf(MuitasTentativasException.class)
                .satisfies(e -> assertThat(((MuitasTentativasException) e).getSegundos()).isEqualTo(1));

        relogio.avancar(Duration.ofSeconds(1));
        assertThatCode(() -> servico.verificarBloqueio(IP, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("erros espalhados por mais de 15 minutos não acumulam (a janela recomeça)")
    void janelaRecomeca() {
        errar(IP, EMAIL, 4);
        relogio.avancar(Duration.ofMinutes(15));
        errar(IP, EMAIL, 4);
        assertThatCode(() -> servico.verificarBloqueio(IP, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("20 erros do mesmo IP com e-mails variados bloqueiam o IP inteiro")
    void bloqueiaIpQueTestaListaDeEmails() {
        for (int i = 0; i < LoginAttemptService.MAX_FALHAS_POR_IP - 1; i++) {
            servico.registrarFalha(IP, "pessoa" + i + "@exemplo.com");
        }
        assertThatCode(() -> servico.verificarBloqueio(IP, "nova@exemplo.com")).doesNotThrowAnyException();

        servico.registrarFalha(IP, "ultima@exemplo.com");
        assertThatThrownBy(() -> servico.verificarBloqueio(IP, "nova@exemplo.com"))
                .isInstanceOf(MuitasTentativasException.class);
        assertThatCode(() -> servico.verificarBloqueio("10.0.0.2", "nova@exemplo.com")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("login certo zera o contador do e-mail")
    void sucessoZeraContadorDoEmail() {
        errar(IP, EMAIL, 4);
        servico.registrarSucesso(IP, EMAIL);
        errar(IP, EMAIL, 4);
        assertThatCode(() -> servico.verificarBloqueio(IP, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("login certo NÃO zera o contador do IP (senão o atacante 'limparia' o limite)")
    void sucessoNaoZeraContadorDoIp() {
        for (int i = 0; i < 19; i++) servico.registrarFalha(IP, "alvo" + i + "@exemplo.com");
        servico.registrarSucesso(IP, "atacante@exemplo.com");
        servico.registrarFalha(IP, "alvo-final@exemplo.com");

        assertThatThrownBy(() -> servico.verificarBloqueio(IP, "qualquer@exemplo.com"))
                .isInstanceOf(MuitasTentativasException.class);
    }
}
