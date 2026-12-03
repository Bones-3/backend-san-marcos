-- Usuario VENDEDOR de prueba para la evaluación.
-- Credenciales: vendedor@veterinaria.com / vendedor123 (hash BCrypt de Spring Security).
-- Cambiar o desactivar esta cuenta antes de exponer la API fuera de un entorno local.
INSERT INTO usuario (correo_usuario, nombres, apellidos, estado_usuario, run_usuario, clave_hash,
                     tipo_usuario, region, comuna, direccion)
SELECT 'vendedor@veterinaria.com', 'Vendedor', 'Demo', TRUE, '111111111',
       '$2a$10$GA8ioTG73iteHVXq2ZSyMuMppmAwSt8NJSEuvj6KkZChu5Zk8o9Ny',
       'VENDEDOR', 'Región Metropolitana de Santiago', 'Santiago', 'Av. Demo 123'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM usuario
    WHERE LOWER(correo_usuario) = 'vendedor@veterinaria.com' OR run_usuario = '111111111'
);
