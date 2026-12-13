package com.example.inventario.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.inventario.config.SecurityConfig;
import com.example.inventario.dto.ProductoRequest;
import com.example.inventario.dto.ProductoResponse;
import com.example.inventario.service.ProductoService;

/** Verifica las reglas por rol de SecurityConfig con un JWT real (mismo secreto e issuer que usuario-service). */
@WebMvcTest(ProductoController.class)
@Import({ SecurityConfig.class, ProductoSecurityTest.SeguridadWeb.class })
@TestPropertySource(properties = "auth.jwt.secret=" + ProductoSecurityTest.SECRETO)
class ProductoSecurityTest {

    static final String SECRETO = "test-secret-for-san-marcos-unit-tests-32-bytes";

    /** El slice @WebMvcTest no activa la seguridad web; esto provee HttpSecurity para SecurityConfig. */
    @TestConfiguration
    @EnableWebSecurity
    static class SeguridadWeb {
    }

    private static final String PRODUCTO_JSON = """
            {"codigo":"TST-001","nombre":"Producto test","categoria":"Salud",
             "precio":1000,"stock":5,"stockCritico":1}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductoService productoService;

    @Test
    void vendedorNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(post("/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PRODUCTO_JSON))
                .andExpect(status().isForbidden());

        verify(productoService, never()).crear(any(ProductoRequest.class));
    }

    @Test
    void adminSiPuedeCrearProductos() throws Exception {
        when(productoService.crear(any(ProductoRequest.class))).thenReturn(new ProductoResponse(
                1L, "TST-001", "Producto test", "Salud", BigDecimal.valueOf(1000), 5, 1, null, null, null));

        mockMvc.perform(post("/productos")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PRODUCTO_JSON))
                .andExpect(status().isCreated());
    }

    private String token(String rol) {
        var clave = new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = NimbusJwtEncoder.withSecretKey(clave).algorithm(MacAlgorithm.HS256).build();
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("san-marcos")
                .subject("test@example.com")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(300))
                .claim("role", rol)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
