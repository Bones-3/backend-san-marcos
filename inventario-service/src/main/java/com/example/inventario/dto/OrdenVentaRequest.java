package com.example.inventario.dto;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Datos del checkout. El usuario y su correo se toman del JWT, no de este body. */
public record OrdenVentaRequest(
        @NotEmpty(message = "debe tener al menos un producto") List<@Valid ItemOrdenVentaRequest> items,
        @NotBlank(message = "es obligatorio") @Size(max = 150, message = "máximo 150 caracteres") String nombreCliente,
        @NotBlank(message = "es obligatoria") @Size(max = 100, message = "máximo 100 caracteres") String region,
        @NotBlank(message = "es obligatoria") @Size(max = 100, message = "máximo 100 caracteres") String comuna,
        @NotBlank(message = "es obligatoria") @Size(max = 190, message = "máximo 190 caracteres") String direccion) {
}
