package com.example.inventario.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ItemOrdenVentaRequest(
        @NotNull(message = "es obligatorio") Long productoId,
        @NotNull(message = "es obligatoria") @Min(value = 1, message = "debe ser mayor a cero") Integer cantidad) {
}
