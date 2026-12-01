package br.com.exemplo.securityapi.config;

import br.com.exemplo.securityapi.carro.CarroRequest;
import br.com.exemplo.securityapi.carro.CarroService;
import br.com.exemplo.securityapi.carro.CondicaoCarro;
import br.com.exemplo.securityapi.perfil.Perfil;
import br.com.exemplo.securityapi.usuario.UsuarioRequest;
import br.com.exemplo.securityapi.usuario.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DadosDemonstracao implements CommandLineRunner {
    private final UsuarioService usuarios;
    private final CarroService carros;
    private final String email;
    private final String senha;

    public DadosDemonstracao(UsuarioService usuarios, CarroService carros,
                             @Value("${app.demo.admin-email}") String email,
                             @Value("${app.demo.admin-password}") String senha) {
        this.usuarios = usuarios;
        this.carros = carros;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(String... args) {
        usuarios.cadastrar(new UsuarioRequest("Administrador", email, senha, Perfil.ADMIN));
        // Valores fictícios, usados somente nos exemplos da API.
        carros.cadastrar(new CarroRequest("Toyota", "Corolla", 2026,
                new BigDecimal("165000.00"), CondicaoCarro.NOVO));
        carros.cadastrar(new CarroRequest("Toyota", "Yaris", 2023,
                new BigDecimal("85000.00"), CondicaoCarro.USADO));
    }
}
