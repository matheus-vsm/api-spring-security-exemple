package br.com.exemplo.securityapi.autenticacao;

import br.com.exemplo.securityapi.perfil.Perfil;
import br.com.exemplo.securityapi.usuario.Usuario;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Validação dos tokens JWT")
class TokenServiceTest {
    private static final String SECRET = "segredo-de-teste-com-pelo-menos-trinta-e-dois-bytes";
    private final RelogioMutavel clock = new RelogioMutavel();
    private final TokenService service = new TokenService(new JwtProperties(SECRET, "teste", Duration.ofMinutes(15), Duration.ofHours(2)), clock);
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        usuario = new Usuario("Teste", "teste@exemplo.com", "hash", Perfil.ADMIN);
        ReflectionTestUtils.setField(usuario, "id", 42L);
    }

    @Nested
    @DisplayName("Expiração sem esperas reais")
    class Expiracao {
        @Test
        @DisplayName("Acesso expira após quinze minutos e refresh permanece válido")
        void acesso() {
            var par = service.emitir(usuario);
            assertThat(service.validar(par.accessToken(), "acesso")).isEqualTo(42L);
            clock.avancar(Duration.ofMinutes(15));
            assertThatThrownBy(() -> service.validar(par.accessToken(), "acesso")).isInstanceOf(BadCredentialsException.class);
            assertThat(service.validar(par.refreshToken(), "refresh")).isEqualTo(42L);
        }

        @Test
        @DisplayName("Refresh também expira")
        void refresh() {
            var par = service.emitir(usuario);
            clock.avancar(Duration.ofHours(2));
            assertThatThrownBy(() -> service.validar(par.refreshToken(), "refresh")).isInstanceOf(BadCredentialsException.class);
        }
    }

    @Nested
    @DisplayName("Integridade e finalidade")
    class Integridade {
        @ParameterizedTest
        @ValueSource(strings = {"assinatura", "emissor", "expiracao-ausente", "sujeito-ausente", "sujeito-invalido", "tipo"})
        @DisplayName("Rejeita assinatura, emissor, identificação ou finalidade inválidos")
        void adulterado(String caso) {
            var builder = JWT.create().withIssuer(caso.equals("emissor") ? "outro" : "teste")
                    .withClaim("tipo", caso.equals("tipo") ? "refresh" : "acesso");
            if (!caso.equals("sujeito-ausente")) {
                builder.withSubject(caso.equals("sujeito-invalido") ? "abc" : "42");
            }
            if (!caso.equals("expiracao-ausente")) {
                builder.withExpiresAt(clock.instant().plusSeconds(600));
            }
            String token = builder.sign(Algorithm.HMAC256(caso.equals("assinatura") ? "outro-segredo" : SECRET));
            assertThatThrownBy(() -> service.validar(token, "acesso")).isInstanceOf(BadCredentialsException.class);
        }
    }

    private static class RelogioMutavel extends Clock {
        private Instant agora = Instant.parse("2026-11-30T12:00:00Z");

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
