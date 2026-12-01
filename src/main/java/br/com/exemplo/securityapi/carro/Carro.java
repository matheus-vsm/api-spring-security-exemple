package br.com.exemplo.securityapi.carro;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "carros")
public class Carro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String marca;
    @Column(nullable = false, length = 100)
    private String modelo;
    @Column(nullable = false)
    private Integer ano;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CondicaoCarro condicao;

    protected Carro() {
    }

    public Carro(CarroRequest dados) {
        atualizar(dados);
    }

    public void atualizar(CarroRequest dados) {
        marca = dados.marca().strip();
        modelo = dados.modelo().strip();
        ano = dados.ano();
        valor = dados.valor();
        condicao = dados.condicao();
    }

    public Long getId() {
        return id;
    }

    public String getMarca() {
        return marca;
    }

    public String getModelo() {
        return modelo;
    }

    public Integer getAno() {
        return ano;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public CondicaoCarro getCondicao() {
        return condicao;
    }
}
