package br.com.exemplo.securityapi.config;

import br.com.exemplo.securityapi.perfil.Perfil;
import br.com.exemplo.securityapi.produto.ProdutoRequest;
import br.com.exemplo.securityapi.produto.ProdutoService;
import br.com.exemplo.securityapi.usuario.UsuarioRequest;
import br.com.exemplo.securityapi.usuario.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DadosDemonstracao implements CommandLineRunner {
    private final UsuarioService usuarios;
    private final ProdutoService produtos;
    private final String email;
    private final String senha;

    public DadosDemonstracao(UsuarioService usuarios, ProdutoService produtos,
                             @Value("${app.demo.admin-email}") String email,
                             @Value("${app.demo.admin-password}") String senha) {
        this.usuarios = usuarios;
        this.produtos = produtos;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(String... args) {
        usuarios.cadastrar(new UsuarioRequest("Administrador", email, senha, Perfil.ADMIN));
        produtos.cadastrar(new ProdutoRequest("Teclado", "Teclado USB", new BigDecimal("149.90")));
        produtos.cadastrar(new ProdutoRequest("Mouse", "Mouse sem fio", new BigDecimal("79.90")));
    }
}
