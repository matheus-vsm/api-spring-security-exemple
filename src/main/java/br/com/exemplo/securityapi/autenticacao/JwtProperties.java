package br.com.exemplo.securityapi.autenticacao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32) String secret,
        @NotBlank String issuer,
        @NotNull Duration accessTtl,
        @NotNull Duration refreshTtl
) {
    public JwtProperties {
        if (accessTtl != null && (accessTtl.isNegative() || accessTtl.isZero())
                || refreshTtl != null && (refreshTtl.isNegative() || refreshTtl.isZero())) {
            throw new IllegalArgumentException("Os tempos de expiração devem ser positivos.");
        }
    }
}
