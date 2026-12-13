package com.example.inventario.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrdenVentaResponse(Long id, Long usuarioId, String correoCliente, String nombreCliente,
        String direccionEnvio, BigDecimal total, String estado, LocalDateTime fecha,
        List<DetalleOrdenVentaResponse> detalle) {
}
