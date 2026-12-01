package br.com.exemplo.securityapi.carro;

import java.math.BigDecimal;

public record CarroResponse(
        Long id,
        String marca,
        String modelo,
        Integer ano,
        BigDecimal valor,
        CondicaoCarro condicao
) {
    public static CarroResponse toResponse(Carro carro) {
        return new CarroResponse(carro.getId(), carro.getMarca(), carro.getModelo(),
                carro.getAno(), carro.getValor(), carro.getCondicao());
    }
}
