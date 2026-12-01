package br.com.exemplo.securityapi.produto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProdutoRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Size(max = 500) String descricao,
        @NotNull @DecimalMin(value = "0.00", inclusive = false)
        @Digits(integer = 10, fraction = 2) BigDecimal preco
) {
}
