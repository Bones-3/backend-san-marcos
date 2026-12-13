package com.sanmarcos.usuario_service.dto;

/** token: acceso (expiresIn segundos). refreshToken: sirve solo para POST /usuario/auth/refresh. */
public record AuthResponse(String token, String refreshToken, String tokenType, long expiresIn,
        long refreshExpiresIn, UsuarioResponse usuario) {
}
