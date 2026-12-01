package br.com.exemplo.securityapi.autenticacao;

import br.com.exemplo.securityapi.usuario.Usuario;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class TokenService {
    private final JwtProperties properties;
    private final Clock clock;
    private final Algorithm algorithm;

    public TokenService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.algorithm = Algorithm.HMAC256(properties.secret());
    }

    public TokenResponse emitir(Usuario usuario) {
        return new TokenResponse(gerar(usuario, "acesso", properties.accessTtl()),
                gerar(usuario, "refresh", properties.refreshTtl()), "Bearer", properties.accessTtl().toSeconds());
    }

    private String gerar(Usuario usuario, String tipo, Duration duracao) {
        Instant agora = clock.instant();
        return JWT.create().withIssuer(properties.issuer()).withSubject(usuario.getId().toString())
                .withJWTId(UUID.randomUUID().toString()).withIssuedAt(agora)
                .withExpiresAt(agora.plus(duracao)).withClaim("tipo", tipo).sign(algorithm);
    }

    public Long validar(String token, String tipo) {
        try {
            if (token == null || token.isBlank()) {
                throw new JWTVerificationException("Token ausente.");
            }
            // O mesmo Clock usado na emissão permite testar a expiração sem esperas reais.
            var verifier = (com.auth0.jwt.JWTVerifier.BaseVerification) JWT.require(algorithm)
                    .withIssuer(properties.issuer()).withClaim("tipo", tipo);
            var jwt = verifier.build(clock).verify(token);
            if (jwt.getSubject() == null || jwt.getExpiresAtAsInstant() == null) {
                throw new JWTVerificationException("Token incompleto.");
            }
            return Long.valueOf(jwt.getSubject());
        } catch (JWTVerificationException | NumberFormatException exception) {
            throw new BadCredentialsException("Token inválido ou expirado.");
        }
    }
}
