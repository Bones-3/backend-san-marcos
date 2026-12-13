CREATE TABLE orden_venta (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    correo_cliente VARCHAR(100) NOT NULL,
    nombre_cliente VARCHAR(150) NOT NULL,
    direccion_envio VARCHAR(400) NOT NULL,
    total DECIMAL(12,2) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    fecha DATETIME NOT NULL,
    INDEX idx_orden_venta_usuario (usuario_id),
    INDEX idx_orden_venta_fecha (fecha)
);

CREATE TABLE detalle_orden_venta (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    orden_venta_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    nombre_producto VARCHAR(255) NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(12,2) NOT NULL,
    subtotal DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_detalle_orden_venta FOREIGN KEY (orden_venta_id) REFERENCES orden_venta(id),
    CONSTRAINT fk_detalle_producto FOREIGN KEY (producto_id) REFERENCES producto(id)
);

ALTER TABLE producto ADD COLUMN precio_oferta DECIMAL(12,2) NULL AFTER precio;

UPDATE producto SET precio_oferta = 37990.00 WHERE id = 1001;
UPDATE producto SET precio_oferta = 17990.00 WHERE id = 1004;
UPDATE producto SET precio_oferta = 5990.00  WHERE id = 1006;
UPDATE producto SET precio_oferta = 8490.00  WHERE id = 1007;
