package br.com.exemplo.securityapi.produto;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "produtos")
public class Produto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String nome;
    @Column(nullable = false, length = 500)
    private String descricao;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal preco;

    protected Produto() {
    }

    public Produto(ProdutoRequest dados) {
        atualizar(dados);
    }

    public void atualizar(ProdutoRequest dados) {
        nome = dados.nome().strip();
        descricao = dados.descricao().strip();
        preco = dados.preco();
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getPreco() {
        return preco;
    }
}
