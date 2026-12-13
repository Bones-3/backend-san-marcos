package com.example.inventario.dto;

import java.math.BigDecimal;

/** precioOferta es null cuando el producto no está en oferta. */
public record ProductoResponse(
        Long id, String codigo, String nombre, String categoria, BigDecimal precio,
        int stock, int stockCritico, String descripcion, String imagen, BigDecimal precioOferta) {
}
