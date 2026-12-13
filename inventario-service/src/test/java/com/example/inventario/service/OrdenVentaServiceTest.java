package com.example.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.example.inventario.dto.ItemOrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaResponse;
import com.example.inventario.exception.ConflictException;
import com.example.inventario.model.Inventario;
import com.example.inventario.model.OrdenVenta;
import com.example.inventario.model.Producto;
import com.example.inventario.repository.InventarioRepository;
import com.example.inventario.repository.OrdenVentaRepository;
import com.example.inventario.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class OrdenVentaServiceTest {
    @Mock OrdenVentaRepository ordenRepository;
    @Mock ProductoRepository productoRepository;
    @Mock InventarioRepository inventarioRepository;
    @Mock StockService stockService;
    @InjectMocks OrdenVentaService service;

    @Test
    void creaLaOrdenUsandoOfertaYDescuentaStockConMotivoVenta() {
        producto(1001L, "Alimento", "42990", "37990", 18);
        producto(1003L, "Correa", "8990", null, 4);
        when(ordenRepository.save(any(OrdenVenta.class))).thenAnswer(inv -> {
            OrdenVenta orden = inv.getArgument(0);
            orden.setId(50L);
            return orden;
        });

        OrdenVentaResponse respuesta = service.crear(request(
                new ItemOrdenVentaRequest(1001L, 2),
                new ItemOrdenVentaRequest(1003L, 1),
                new ItemOrdenVentaRequest(1001L, 1)), 7L, "cliente@gmail.com");

        assertThat(respuesta.id()).isEqualTo(50L);
        assertThat(respuesta.estado()).isEqualTo("Pagada");
        assertThat(respuesta.usuarioId()).isEqualTo(7L);
        assertThat(respuesta.correoCliente()).isEqualTo("cliente@gmail.com");
        assertThat(respuesta.direccionEnvio()).isEqualTo("Av. Siempre Viva 123, Santiago, Región Metropolitana");
        // Las líneas repetidas se juntan: 3 × 37.990 (oferta) + 1 × 8.990
        assertThat(respuesta.detalle()).hasSize(2);
        assertThat(respuesta.detalle().get(0).cantidad()).isEqualTo(3);
        assertThat(respuesta.detalle().get(0).precioUnitario()).isEqualByComparingTo("37990");
        assertThat(respuesta.total()).isEqualByComparingTo("122960");

        verify(stockService).ajustar(1001L, -3, "VENTA", null);
        verify(stockService).ajustar(1003L, -1, "VENTA", null);
    }

    @Test
    void rechazaConStockInsuficienteSinDescontarNiGuardarNada() {
        producto(1001L, "Alimento", "42990", null, 18);
        producto(1003L, "Correa", "8990", null, 4);

        assertThatThrownBy(() -> service.crear(request(
                new ItemOrdenVentaRequest(1001L, 1),
                new ItemOrdenVentaRequest(1003L, 5)), 7L, "cliente@gmail.com"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Stock insuficiente")
                .hasMessageContaining("Correa");

        verify(stockService, never()).ajustar(anyLong(), anyInt(), anyString(), any());
        verify(ordenRepository, never()).save(any());
    }

    private void producto(Long id, String nombre, String precio, String oferta, int stock) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setPrecio(new BigDecimal(precio));
        producto.setPrecioOferta(oferta == null ? null : new BigDecimal(oferta));
        producto.setActivo(true);
        Inventario inventario = new Inventario();
        inventario.setProductoId(id);
        inventario.setStockActual(stock);
        lenient().when(productoRepository.findById(id)).thenReturn(Optional.of(producto));
        lenient().when(inventarioRepository.findByProductoIdForUpdate(id)).thenReturn(Optional.of(inventario));
    }

    private static OrdenVentaRequest request(ItemOrdenVentaRequest... items) {
        return new OrdenVentaRequest(List.of(items), "Cliente Prueba", "Región Metropolitana", "Santiago",
                "Av. Siempre Viva 123");
    }
}
