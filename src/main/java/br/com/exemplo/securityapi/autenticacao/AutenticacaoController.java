package br.com.exemplo.securityapi.autenticacao;

import br.com.exemplo.securityapi.usuario.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação")
public class AutenticacaoController {
    private final AuthenticationManager manager;
    private final UsuarioService usuarios;
    private final TokenService tokens;

    public AutenticacaoController(AuthenticationManager manager, UsuarioService usuarios, TokenService tokens) {
        this.manager = manager;
        this.usuarios = usuarios;
        this.tokens = tokens;
    }

    @PostMapping("/login")
    @Operation(summary = "Fazer login e obter tokens de acesso e renovação")
    public ResponseEntity<TokenResponse> login(@RequestBody @Valid LoginRequest dados) {
        var autenticacao = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                UsuarioService.normalizarEmail(dados.email()), dados.senha()));
        return resposta(tokens.emitir(usuarios.buscarPorEmail(autenticacao.getName())));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar tokens", description = "O refresh anterior permanece válido até expirar.")
    public ResponseEntity<TokenResponse> refresh(@RequestBody @Valid RefreshRequest dados) {
        Long usuarioId = tokens.validar(dados.refreshToken(), "refresh");
        return resposta(tokens.emitir(usuarios.buscarPorId(usuarioId)));
    }

    private ResponseEntity<TokenResponse> resposta(TokenResponse resposta) {
        // Envia Cache-Control: no-store no header para instruir clientes e proxies a não armazenar
        // em cache esta resposta, pois ela contém tokens. Não altera a validade dos tokens.
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resposta);
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 64) String senha) {
    }

    public record RefreshRequest(
            @NotBlank @Size(max = 4096) String refreshToken) {
    }
}
