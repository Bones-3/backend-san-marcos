package com.example.inventario.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.example.inventario.dto.OrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaResponse;
import com.example.inventario.exception.ErrorResponse;
import com.example.inventario.service.OrdenVentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/ordenes-venta")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Órdenes de venta", description = "Checkout de la tienda e historial de compras")
public class OrdenVentaController {
    private final OrdenVentaService ordenVentaService;

    @Operation(summary = "Crear orden de venta (checkout)",
            description = "Rol CLIENTE o ADMIN. El usuario y el correo se toman del JWT (claims userId y sub). "
                    + "Descuenta el stock con motivo VENTA y usa el precio de oferta si existe.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Orden pagada",
            content = @Content(schema = @Schema(implementation = OrdenVentaResponse.class))),
        @ApiResponse(responseCode = "400", description = "Datos inválidos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "Rol sin permiso", content = @Content),
        @ApiResponse(responseCode = "404", description = "Producto no encontrado",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "Stock insuficiente; no se guarda nada",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<OrdenVentaResponse> crear(@Valid @RequestBody OrdenVentaRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Long usuarioId = usuarioId(jwt);
        log.info("POST /ordenes-venta - usuario {} con {} líneas", usuarioId, request.items().size());
        OrdenVentaResponse creada = ordenVentaService.crear(request, usuarioId, jwt.getSubject());
        log.info("Orden de venta {} creada por un total de {}", creada.id(), creada.total());
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @Operation(summary = "Listar órdenes de venta", description = "Rol ADMIN o VENDEDOR. Más recientes primero.")
    @ApiResponse(responseCode = "200", description = "Lista de órdenes",
        content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrdenVentaResponse.class))))
    @GetMapping
    public List<OrdenVentaResponse> listar() {
        return ordenVentaService.listar();
    }

    @Operation(summary = "Historial de compras del usuario del token", description = "Cualquier usuario autenticado.")
    @ApiResponse(responseCode = "200", description = "Órdenes del usuario",
        content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrdenVentaResponse.class))))
    @GetMapping("/mias")
    public List<OrdenVentaResponse> mias(@AuthenticationPrincipal Jwt jwt) {
        return ordenVentaService.listarPorUsuario(usuarioId(jwt));
    }

    @Operation(summary = "Historial de compras de un usuario", description = "Rol ADMIN.")
    @ApiResponse(responseCode = "200", description = "Órdenes del usuario",
        content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrdenVentaResponse.class))))
    @GetMapping("/usuario/{usuarioId}")
    public List<OrdenVentaResponse> porUsuario(@PathVariable Long usuarioId) {
        return ordenVentaService.listarPorUsuario(usuarioId);
    }

    @Operation(summary = "Obtener una orden de venta con su detalle", description = "Rol ADMIN o VENDEDOR.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Orden encontrada",
            content = @Content(schema = @Schema(implementation = OrdenVentaResponse.class))),
        @ApiResponse(responseCode = "404", description = "Orden no encontrada",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public OrdenVentaResponse obtener(@PathVariable Long id) {
        return ordenVentaService.obtener(id);
    }

    /** El claim userId llega como número en el JWT emitido por usuario-service. */
    private static Long usuarioId(Jwt jwt) {
        Object valor = jwt.getClaim("userId");
        if (valor instanceof Number n) return n.longValue();
        if (valor instanceof String s && !s.isBlank()) return Long.valueOf(s);
        return null;
    }
}
