package com.sanmarcos.usuario_service.service;

import java.time.Instant;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import com.sanmarcos.usuario_service.exception.UnauthorizedException;
import com.sanmarcos.usuario_service.model.Usuario;

@Service
public class TokenService {
    public static final String ISSUER = "san-marcos";
    public static final String CLAIM_TYPE = "type";
    public static final String TYPE_REFRESH = "refresh";

    private final JwtEncoder encoder;
    /** Decodifica solo refresh tokens: misma firma e issuer, y exige type = "refresh". */
    private final NimbusJwtDecoder refreshDecoder;

    @Value("${app.auth.token-seconds:3600}")
    private long tokenSeconds;

    @Value("${app.auth.refresh-token-seconds:604800}")
    private long refreshTokenSeconds;

    public TokenService(JwtEncoder encoder, SecretKey jwtSecretKey) {
        this.encoder = encoder;
        this.refreshDecoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> esRefresh = new JwtClaimValidator<String>(CLAIM_TYPE, TYPE_REFRESH::equals);
        this.refreshDecoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(ISSUER), esRefresh));
    }

    /** Token de acceso (1 hora por defecto). */
    public String crearToken(Usuario usuario) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString()) // jti: cada token es único aunque se emita en el mismo segundo
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(tokenSeconds))
                .subject(usuario.getCorreoUsuario())
                .claim("userId", usuario.getId())
                .claim("role", usuario.getTipoUsuario().name())
                .build();
        return firmar(claims);
    }

    /**
     * Refresh token (7 días por defecto). No lleva "role", y "type": "refresh" hace que
     * los servicios lo rechacen como token de acceso.
     */
    public String crearRefreshToken(Usuario usuario) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(refreshTokenSeconds))
                .subject(usuario.getCorreoUsuario())
                .claim("userId", usuario.getId())
                .claim(CLAIM_TYPE, TYPE_REFRESH)
                .build();
        return firmar(claims);
    }

    /** Verifica firma, issuer, vencimiento y type del refresh token. */
    public Jwt validarRefreshToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token inválido o vencido");
        }
        try {
            return refreshDecoder.decode(refreshToken);
        } catch (JwtException ex) {
            throw new UnauthorizedException("Refresh token inválido o vencido");
        }
    }

    public long getTokenSeconds() {
        return tokenSeconds;
    }

    public long getRefreshTokenSeconds() {
        return refreshTokenSeconds;
    }

    private String firmar(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
