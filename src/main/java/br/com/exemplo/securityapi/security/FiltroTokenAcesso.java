package br.com.exemplo.securityapi.security;

import br.com.exemplo.securityapi.autenticacao.TokenService;
import br.com.exemplo.securityapi.usuario.UsuarioService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class FiltroTokenAcesso extends OncePerRequestFilter {
    private final TokenService tokens;
    private final UsuarioService usuarios;

    public FiltroTokenAcesso(TokenService tokens, UsuarioService usuarios) {
        this.tokens = tokens;
        this.usuarios = usuarios;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/auth/login") || path.equals("/auth/refresh")
                || path.equals("/swagger-ui.html") || path.startsWith("/swagger-ui/")
                || path.equals("/v3/api-docs") || path.startsWith("/v3/api-docs/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null) {
            try {
                if (!header.regionMatches(true, 0, "Bearer ", 0, 7)) {
                    throw new org.springframework.security.authentication.BadCredentialsException("Esquema inválido.");
                }
                var usuario = usuarios.buscarPorId(tokens.validar(header.substring(7), "acesso"));
                var detalhes = usuarios.detalhes(usuario);
                var contexto = SecurityContextHolder.createEmptyContext();
                contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        detalhes, null, detalhes.getAuthorities()));
                SecurityContextHolder.setContext(contexto);
            } catch (AuthenticationException exception) {
                SecurityContextHolder.clearContext();
                RespostaSeguranca.escrever(response, 401);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
