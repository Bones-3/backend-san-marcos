package com.sanmarcos.usuario_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.sanmarcos.usuario_service.repository.UsuarioRepository;

/** POST /usuario/auth/refresh y rechazo del refresh token como token de acceso. */
@SpringBootTest(classes = UsuarioServiceApplication.class)
@AutoConfigureMockMvc
class RefreshTokenIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @Autowired UsuarioRepository usuarios;

    @Test
    void loginEntregaRefreshTokenYRefreshValidoDevuelveTokensNuevos() throws Exception {
        String login = registrarYLoguear("refresh-ok@example.com", "111111111");
        String refreshToken = JsonPath.read(login, "$.refreshToken");
        assertThat(refreshToken).isNotBlank();
        assertThat((Integer) JsonPath.read(login, "$.refreshExpiresIn")).isEqualTo(604800);

        String respuesta = mvc.perform(post("/usuario/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.usuario.correo").value("refresh-ok@example.com"))
                .andReturn().getResponse().getContentAsString();

        // El token nuevo sirve como token de acceso y es distinto aunque se emita en el mismo segundo (jti).
        String nuevoToken = JsonPath.read(respuesta, "$.token");
        assertThat(nuevoToken).isNotEqualTo(JsonPath.read(login, "$.token"));
        assertThat((String) JsonPath.read(respuesta, "$.refreshToken")).isNotEqualTo(refreshToken);
        mvc.perform(get("/usuario/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + nuevoToken))
                .andExpect(status().isOk());
    }

    @Test
    void refreshVencidoResponde401() throws Exception {
        registrarYLoguear("refresh-vencido@example.com", "222222222");
        Instant hace = Instant.now().minusSeconds(3600);
        String vencido = firmar(JwtClaimsSet.builder()
                .issuer("san-marcos")
                .subject("refresh-vencido@example.com")
                .issuedAt(hace.minusSeconds(60))
                .expiresAt(hace)
                .claim("type", "refresh")
                .build());

        refrescar(vencido).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenConTypeIncorrectoResponde401() throws Exception {
        String login = registrarYLoguear("refresh-tipo@example.com", "333333333");
        // Un token de acceso no sirve para refrescar.
        refrescar(JsonPath.read(login, "$.token")).andExpect(status().isUnauthorized());

        Instant ahora = Instant.now();
        String otroTipo = firmar(JwtClaimsSet.builder()
                .issuer("san-marcos")
                .subject("refresh-tipo@example.com")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(600))
                .claim("type", "access")
                .build());
        refrescar(otroTipo).andExpect(status().isUnauthorized());

        refrescar("no-es-un-jwt").andExpect(status().isUnauthorized());
        mvc.perform(post("/usuario/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenUsadoComoTokenDeAccesoResponde401() throws Exception {
        String login = registrarYLoguear("refresh-acceso@example.com", "444444444");
        String refreshToken = JsonPath.read(login, "$.refreshToken");

        mvc.perform(get("/usuario/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshDeUsuarioInactivoResponde401() throws Exception {
        String login = registrarYLoguear("refresh-inactivo@example.com", "555555555");
        String refreshToken = JsonPath.read(login, "$.refreshToken");
        var usuario = usuarios.findByCorreoUsuarioIgnoreCase("refresh-inactivo@example.com").orElseThrow();
        usuario.setEstadoUsuario(false);
        usuarios.save(usuario);

        refrescar(refreshToken).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions refrescar(String refreshToken) throws Exception {
        return mvc.perform(post("/usuario/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private String registrarYLoguear(String correo, String run) throws Exception {
        mvc.perform(post("/usuario/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"run":"%s","nombre":"Ana","apellidos":"Rojas","correo":"%s","clave":"secreto",
                         "region":"RM","comuna":"Santiago","direccion":"Calle 1"}
                        """.formatted(run, correo)))
                .andExpect(status().isCreated());
        return mvc.perform(post("/usuario/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"clave\":\"secreto\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String firmar(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
