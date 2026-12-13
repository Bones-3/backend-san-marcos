package com.example.inventario.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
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
import com.example.inventario.dto.OrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaResponse;
import com.example.inventario.exception.ConflictException;
import com.example.inventario.service.OrdenVentaService;

/** Reglas por rol de /ordenes-venta con un JWT real (mismo secreto e issuer que usuario-service). */
@WebMvcTest(OrdenVentaController.class)
@Import({ SecurityConfig.class, OrdenVentaSecurityTest.SeguridadWeb.class })
@TestPropertySource(properties = "auth.jwt.secret=" + OrdenVentaSecurityTest.SECRETO)
class OrdenVentaSecurityTest {

    static final String SECRETO = "test-secret-for-san-marcos-unit-tests-32-bytes";

    @TestConfiguration
    @EnableWebSecurity
    static class SeguridadWeb {
    }

    private static final String ORDEN_JSON = """
            {"items":[{"productoId":1001,"cantidad":2}],
             "nombreCliente":"Cliente Prueba","region":"Región Metropolitana",
             "comuna":"Santiago","direccion":"Av. Siempre Viva 123"}
            """;

    private static final OrdenVentaResponse ORDEN = new OrdenVentaResponse(50L, 7L, "cliente@gmail.com",
            "Cliente Prueba", "Av. Siempre Viva 123, Santiago, Región Metropolitana", BigDecimal.valueOf(75980),
            "Pagada", LocalDateTime.now(), List.of());

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrdenVentaService ordenVentaService;

    @Test
    void vendedorPuedeListarOrdenes() throws Exception {
        when(ordenVentaService.listar()).thenReturn(List.of(ORDEN));

        mockMvc.perform(get("/ordenes-venta").header(HttpHeaders.AUTHORIZATION, bearer("VENDEDOR", 2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(50));
    }

    @Test
    void vendedorRecibe403AlCrear() throws Exception {
        mockMvc.perform(post("/ordenes-venta")
                .header(HttpHeaders.AUTHORIZATION, bearer("VENDEDOR", 2L))
                .contentType(MediaType.APPLICATION_JSON)
                .content(ORDEN_JSON))
                .andExpect(status().isForbidden());

        verify(ordenVentaService, never()).crear(any(), any(), any());
    }

    @Test
    void clientePuedeCrearConUsuarioYCorreoDelToken() throws Exception {
        when(ordenVentaService.crear(any(OrdenVentaRequest.class), eq(7L), eq("cliente@gmail.com"))).thenReturn(ORDEN);

        mockMvc.perform(post("/ordenes-venta")
                .header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 7L))
                .contentType(MediaType.APPLICATION_JSON)
                .content(ORDEN_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("Pagada"));
    }

    @Test
    void stockInsuficienteResponde409ConMensaje() throws Exception {
        when(ordenVentaService.crear(any(), any(), any()))
                .thenThrow(new ConflictException("Stock insuficiente para: Correa (pedido: 5, disponible: 4)"));

        mockMvc.perform(post("/ordenes-venta")
                .header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 7L))
                .contentType(MediaType.APPLICATION_JSON)
                .content(ORDEN_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Stock insuficiente para: Correa (pedido: 5, disponible: 4)"));
    }

    @Test
    void clientePuedeVerSusCompras() throws Exception {
        when(ordenVentaService.listarPorUsuario(7L)).thenReturn(List.of(ORDEN));

        mockMvc.perform(get("/ordenes-venta/mias").header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].usuarioId").value(7));
    }

    @Test
    void clienteNoPuedeListarTodasNiVerHistorialAjeno() throws Exception {
        mockMvc.perform(get("/ordenes-venta").header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 7L)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/ordenes-venta/usuario/8").header(HttpHeaders.AUTHORIZATION, bearer("CLIENTE", 7L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorNoVeHistorialPorUsuarioPeroAdminSi() throws Exception {
        when(ordenVentaService.listarPorUsuario(8L)).thenReturn(List.of());

        mockMvc.perform(get("/ordenes-venta/usuario/8").header(HttpHeaders.AUTHORIZATION, bearer("VENDEDOR", 2L)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/ordenes-venta/usuario/8").header(HttpHeaders.AUTHORIZATION, bearer("ADMIN", 1L)))
                .andExpect(status().isOk());
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(get("/ordenes-venta/mias")).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenNoSirveComoTokenDeAcceso() throws Exception {
        var clave = new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = NimbusJwtEncoder.withSecretKey(clave).algorithm(MacAlgorithm.HS256).build();
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("san-marcos")
                .subject("cliente@gmail.com")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(300))
                .claim("userId", 7L)
                .claim("type", "refresh")
                .build();
        String refresh = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mockMvc.perform(get("/ordenes-venta/mias").header(HttpHeaders.AUTHORIZATION, "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
        verify(ordenVentaService, never()).listarPorUsuario(any());
    }

    private String bearer(String rol, Long userId) {
        var clave = new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = NimbusJwtEncoder.withSecretKey(clave).algorithm(MacAlgorithm.HS256).build();
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("san-marcos")
                .subject(rol.equals("CLIENTE") ? "cliente@gmail.com" : rol.toLowerCase() + "@duoc.cl")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(300))
                .claim("role", rol)
                .claim("userId", userId)
                .build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
