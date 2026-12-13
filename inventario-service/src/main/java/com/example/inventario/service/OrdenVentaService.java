package com.example.inventario.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.inventario.dto.DetalleOrdenVentaResponse;
import com.example.inventario.dto.ItemOrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaRequest;
import com.example.inventario.dto.OrdenVentaResponse;
import com.example.inventario.exception.BadRequestException;
import com.example.inventario.exception.ConflictException;
import com.example.inventario.exception.NotFoundException;
import com.example.inventario.model.DetalleOrdenVenta;
import com.example.inventario.model.Inventario;
import com.example.inventario.model.OrdenVenta;
import com.example.inventario.model.Producto;
import com.example.inventario.repository.InventarioRepository;
import com.example.inventario.repository.OrdenVentaRepository;
import com.example.inventario.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrdenVentaService {
    public static final String ESTADO_PAGADA = "Pagada";
    public static final String MOTIVO_VENTA = "VENTA";

    private final OrdenVentaRepository ordenRepository;
    private final ProductoRepository productoRepository;
    private final InventarioRepository inventarioRepository;
    private final StockService stockService;

    /**
     * Crea la orden en una sola transacción: primero valida el stock de todos los productos
     * (con bloqueo de fila) y, solo si alcanza para todos, descuenta el stock y guarda la orden.
     */
    @Transactional
    public OrdenVentaResponse crear(OrdenVentaRequest request, Long usuarioId, String correo) {
        if (usuarioId == null || correo == null || correo.isBlank()) {
            throw new BadRequestException("El token no identifica al usuario");
        }
        Map<Long, Integer> cantidades = agrupar(request.items());

        List<DetalleOrdenVenta> detalles = new ArrayList<>();
        List<String> sinStock = new ArrayList<>();
        for (Map.Entry<Long, Integer> item : cantidades.entrySet()) {
            Producto producto = productoRepository.findById(item.getKey())
                    .filter(Producto::isActivo)
                    .orElseThrow(() -> new NotFoundException("Producto no encontrado: " + item.getKey()));
            Inventario inventario = inventarioRepository.findByProductoIdForUpdate(producto.getId())
                    .orElseThrow(() -> new NotFoundException("Inventario no encontrado para producto: " + producto.getId()));
            if (inventario.getStockActual() < item.getValue()) {
                sinStock.add("%s (pedido: %d, disponible: %d)"
                        .formatted(producto.getNombre(), item.getValue(), inventario.getStockActual()));
                continue;
            }
            detalles.add(detalle(producto, item.getValue()));
        }
        if (!sinStock.isEmpty()) {
            throw new ConflictException("Stock insuficiente para: " + String.join(", ", sinStock));
        }

        OrdenVenta orden = new OrdenVenta();
        orden.setUsuarioId(usuarioId);
        orden.setCorreoCliente(correo);
        orden.setNombreCliente(request.nombreCliente().trim());
        orden.setDireccionEnvio("%s, %s, %s".formatted(request.direccion().trim(),
                request.comuna().trim(), request.region().trim()));
        orden.setEstado(ESTADO_PAGADA);
        orden.setFecha(LocalDateTime.now());
        detalles.forEach(orden::agregarDetalle);
        orden.setTotal(detalles.stream().map(DetalleOrdenVenta::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add));

        for (DetalleOrdenVenta d : detalles) {
            stockService.ajustar(d.getProducto().getId(), -d.getCantidad(), MOTIVO_VENTA, null);
        }
        return respuesta(ordenRepository.save(orden));
    }

    @Transactional(readOnly = true)
    public List<OrdenVentaResponse> listar() {
        return ordenRepository.findAllByOrderByFechaDescIdDesc().stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public OrdenVentaResponse obtener(Long id) {
        return ordenRepository.findWithDetallesById(id).map(this::respuesta)
                .orElseThrow(() -> new NotFoundException("Orden de venta no encontrada: " + id));
    }

    @Transactional(readOnly = true)
    public List<OrdenVentaResponse> listarPorUsuario(Long usuarioId) {
        return ordenRepository.findByUsuarioIdOrderByFechaDescIdDesc(usuarioId).stream().map(this::respuesta).toList();
    }

    /** Junta líneas repetidas del mismo producto, conservando el orden del carrito. */
    private Map<Long, Integer> agrupar(List<ItemOrdenVentaRequest> items) {
        if (items == null || items.isEmpty()) throw new BadRequestException("La orden debe tener al menos un producto");
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (ItemOrdenVentaRequest item : items) {
            if (item.productoId() == null || item.cantidad() == null || item.cantidad() <= 0) {
                throw new BadRequestException("Cada producto debe tener id y una cantidad mayor a cero");
            }
            cantidades.merge(item.productoId(), item.cantidad(), Integer::sum);
        }
        return cantidades;
    }

    private DetalleOrdenVenta detalle(Producto producto, int cantidad) {
        BigDecimal precio = producto.precioVenta();
        DetalleOrdenVenta detalle = new DetalleOrdenVenta();
        detalle.setProducto(producto);
        detalle.setNombreProducto(producto.getNombre());
        detalle.setCantidad(cantidad);
        detalle.setPrecioUnitario(precio);
        detalle.setSubtotal(precio.multiply(BigDecimal.valueOf(cantidad)));
        return detalle;
    }

    private OrdenVentaResponse respuesta(OrdenVenta orden) {
        List<DetalleOrdenVentaResponse> detalle = orden.getDetalles().stream()
                .map(d -> new DetalleOrdenVentaResponse(d.getId(), d.getProducto().getId(), d.getNombreProducto(),
                        d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal()))
                .toList();
        return new OrdenVentaResponse(orden.getId(), orden.getUsuarioId(), orden.getCorreoCliente(),
                orden.getNombreCliente(), orden.getDireccionEnvio(), orden.getTotal(), orden.getEstado(),
                orden.getFecha(), detalle);
    }
}
