package br.com.exemplo.securityapi.carro;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/carros")
@Tag(name = "Carros")
@SecurityRequirement(name = "bearerAuth")
public class CarroController {
    private final CarroService service;

    public CarroController(CarroService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Listar carros — VENDEDOR e superiores")
    public ResponseEntity<List<CarroResponse>> listar() {
        return ResponseEntity.ok(service.listar());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Consultar carro — VENDEDOR e superiores")
    public ResponseEntity<CarroResponse> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscar(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Cadastrar carro — GERENTE e ADMIN")
    public ResponseEntity<CarroResponse> cadastrar(@RequestBody @Valid CarroRequest dados, UriComponentsBuilder uriBuilder) {
        CarroResponse carro = service.cadastrar(dados);
        URI uri = uriBuilder.path("/carros/{id}").buildAndExpand(carro.id()).toUri();

        return ResponseEntity.created(uri).body(carro);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Alterar carro — GERENTE e ADMIN")
    public ResponseEntity<CarroResponse> atualizar(@PathVariable Long id, @RequestBody @Valid CarroRequest dados) {
        return ResponseEntity.ok(service.atualizar(id, dados));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('GERENTE')")
    @Operation(summary = "Excluir carro — GERENTE e ADMIN")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
