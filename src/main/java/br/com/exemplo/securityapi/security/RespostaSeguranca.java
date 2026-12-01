package br.com.exemplo.securityapi.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class RespostaSeguranca {
    private RespostaSeguranca() {
    }

    public static void escrever(HttpServletResponse response, int status) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (status == 401) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        String detalhe = status == 401 ? "Autenticação ausente, inválida ou expirada." : "Seu perfil não permite esta operação.";
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + (status == 401 ? "Não autenticado" : "Acesso negado")
                + "\",\"status\":" + status + ",\"detail\":\"" + detalhe + "\"}");
    }
}
