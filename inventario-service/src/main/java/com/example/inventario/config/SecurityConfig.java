package com.example.inventario.config;

import java.nio.charset.StandardCharsets;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {
        http.csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/productos", "/productos/**", "/categorias", "/categorias/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Órdenes de venta: las reglas específicas van antes que el GET /** general.
                        .requestMatchers(HttpMethod.POST, "/ordenes-venta").hasAnyRole("CLIENTE", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/ordenes-venta/mias").authenticated()
                        .requestMatchers(HttpMethod.GET, "/ordenes-venta/usuario/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/ordenes-venta", "/ordenes-venta/**").hasAnyRole("ADMIN", "VENDEDOR")
                        // Dashboard y reportes solo para ADMIN.
                        .requestMatchers("/dashboard", "/dashboard/**", "/reportes", "/reportes/**").hasRole("ADMIN")
                        // VENDEDOR solo puede leer (productos, inventario, movimientos, reposiciones).
                        .requestMatchers(HttpMethod.GET, "/**").hasAnyRole("ADMIN", "VENDEDOR")
                        .anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${auth.jwt.secret:}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0) {
            try {
                KeyGenerator generator = KeyGenerator.getInstance("HmacSHA256");
                generator.init(256);
                SecretKey ephemeral = generator.generateKey();
                bytes = ephemeral.getEncoded();
            } catch (java.security.NoSuchAlgorithmException ex) {
                throw new IllegalStateException("No se pudo generar una clave JWT temporal", ex);
            }
        }
        if (bytes.length < 32) {
            throw new IllegalStateException("AUTH_JWT_SECRET debe tener al menos 32 bytes UTF-8");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(bytes, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build();
        // Un refresh token de usuario-service (type = "refresh") no sirve como token de acceso.
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("san-marcos"),
                jwt -> "refresh".equals(jwt.getClaimAsString("type"))
                        ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                                "Un refresh token no sirve como token de acceso", null))
                        : OAuth2TokenValidatorResult.success()));
        return decoder;
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

}
