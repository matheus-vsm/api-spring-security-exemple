package br.com.exemplo.securityapi.carro;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CarroRequest(
        @NotBlank @Size(max = 100) String marca,
        @NotBlank @Size(max = 100) String modelo,
        @NotNull @Min(1886) @Max(2100) Integer ano,
        @NotNull @DecimalMin(value = "0.00", inclusive = false)
        @Digits(integer = 10, fraction = 2) BigDecimal valor,
        @NotNull CondicaoCarro condicao
) {
}
