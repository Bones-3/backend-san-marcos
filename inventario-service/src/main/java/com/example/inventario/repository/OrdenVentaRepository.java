package com.example.inventario.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.inventario.model.OrdenVenta;

public interface OrdenVentaRepository extends JpaRepository<OrdenVenta, Long> {
    @EntityGraph(attributePaths = "detalles")
    List<OrdenVenta> findAllByOrderByFechaDescIdDesc();

    @EntityGraph(attributePaths = "detalles")
    List<OrdenVenta> findByUsuarioIdOrderByFechaDescIdDesc(Long usuarioId);

    @EntityGraph(attributePaths = "detalles")
    Optional<OrdenVenta> findWithDetallesById(Long id);
}
