package com.example.inventario.dto;

import java.math.BigDecimal;

public record DetalleOrdenVentaResponse(Long id, Long productoId, String nombreProducto, int cantidad,
        BigDecimal precioUnitario, BigDecimal subtotal) {
}
