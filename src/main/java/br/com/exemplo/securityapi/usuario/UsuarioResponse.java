package br.com.exemplo.securityapi.usuario;

import br.com.exemplo.securityapi.perfil.Perfil;

public record UsuarioResponse(
        Long id,
        String nome,
        String email,
        Perfil perfil
) {
    public static UsuarioResponse toResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPerfil());
    }
}
