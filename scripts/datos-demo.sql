\set ON_ERROR_STOP on
BEGIN;
SELECT pg_advisory_xact_lock(4203, 2026);

-- Cuentas operativas de demostracion. Clave: DemoLab2026!
INSERT INTO usuarios (username, password, rol)
SELECT nombre, '$2a$10$E/B.I24ZQGjxKuR0ksSaEuNnjVoYC3mDJl2cu5tvQ4zYtCXvWQ.Cu', rol
FROM (VALUES ('demo_atencion', 'ATENCION'), ('demo_quimico', 'QUIMICO'), ('demo_usuario', 'USUARIO')) AS datos(nombre, rol)
ON CONFLICT (username) DO NOTHING;

DO $demo$
DECLARE
    datos record;
    paciente bigint;
    formula bigint;
    codigo text;
    material record;
    insumo bigint;
BEGIN
    FOR datos IN SELECT * FROM (VALUES
        (1, 'Valeria', 'Rojas Mendoza', 'Jr. Los Cedros 214, Lima', 'Gel base de hidroxietilcelulosa', 'Frasco de 60 g', 'Hidroxietilcelulosa', 'Agua purificada', 'Revision de solicitud'),
        (2, 'Mateo', 'Salazar Quispe', 'Av. Las Palmeras 320, Lima', 'Base humectante con glicerina', 'Tarro de 100 g', 'Glicerina', 'Agua purificada', 'Recojo de preparacion'),
        (3, 'Camila', 'Vargas Leon', 'Jr. Los Olivos 158, Lima', 'Crema base no ionica', 'Tarro de 50 g', 'Crema base no ionica', 'Glicerina', 'Confirmacion de presentacion'),
        (4, 'Diego', 'Paredes Huaman', 'Av. Los Sauces 472, Lima', 'Gel base transparente', 'Frasco de 100 g', 'Hidroxietilcelulosa', 'Agua purificada', 'Coordinacion de entrega'),
        (5, 'Lucia', 'Medina Castro', 'Jr. Las Gardenias 165, Lima', 'Vehiculo acuoso', 'Frasco de 120 ml', 'Agua purificada', 'Glicerina', 'Verificacion de pedido'),
        (6, 'Nicolas', 'Torres Aguirre', 'Av. Los Alamos 248, Lima', 'Base de crema ligera', 'Tarro de 30 g', 'Crema base no ionica', 'Glicerina', 'Registro de entrega'),
        (7, 'Sofia', 'Herrera Rios', 'Jr. Las Begonias 309, Lima', 'Base de gel acuoso', 'Frasco de 120 g', 'Hidroxietilcelulosa', 'Agua purificada', 'Revision de referencia'),
        (8, 'Gabriel', 'Flores Navarro', 'Av. Las Orquideas 182, Lima', 'Vehiculo de glicerina', 'Frasco de 60 ml', 'Glicerina', 'Agua purificada', 'Reprogramacion de recojo')
    ) AS datos(n, nombres, apellidos, direccion, formula, presentacion, ingrediente_a, ingrediente_b, motivo)
    LOOP
        codigo := '998042' || lpad(datos.n::text, 2, '0');
        INSERT INTO pacientes (dni, nombres, apellidos, telefono, direccion)
        VALUES (codigo, datos.nombres, datos.apellidos, '9008042' || lpad(datos.n::text, 2, '0'), datos.direccion)
        ON CONFLICT (dni) DO NOTHING
        RETURNING id INTO paciente;
        IF NOT FOUND THEN CONTINUE; END IF;

        INSERT INTO formulas (nombre, presentacion, indicaciones, paciente_id)
        VALUES (datos.formula, datos.presentacion, 'Registro ficticio para pruebas del sistema.', paciente)
        RETURNING id INTO formula;

        INSERT INTO ingredientes (nombre, cantidad, unidad, formula_id)
        VALUES (datos.ingrediente_a, 10 + datos.n, CASE WHEN datos.n IN (2, 5, 8) THEN 'ml' ELSE 'g' END, formula),
               (datos.ingrediente_b, 2.5, 'ml', formula);

        INSERT INTO recetas (formula_id, fecha, referencia)
        VALUES (formula, CURRENT_DATE - datos.n, 'RX-LAB-' || lpad(datos.n::text, 3, '0'));

        INSERT INTO citas (paciente_id, fecha, motivo, estado)
        VALUES (paciente,
                (CURRENT_DATE + CASE WHEN datos.n <= 4 THEN datos.n ELSE -datos.n END) + TIME '10:00',
                datos.motivo,
                CASE WHEN datos.n <= 4 THEN 'PROGRAMADA' WHEN datos.n <= 6 THEN 'ATENDIDA' ELSE 'CANCELADA' END);
    END LOOP;

    FOR material IN
        SELECT * FROM (VALUES
            ('Hidroxietilcelulosa', 'g', 60, 15),
            ('Agua purificada', 'ml', 12, 20),
            ('Crema base no ionica', 'g', 30, 15),
            ('Glicerina', 'ml', 15, 15),
            ('Frasco PET ambar de 60 ml', 'unidad', 35, 20),
            ('Tarro de polipropileno de 50 g', 'unidad', 0, 15)
        ) AS datos(nombre, unidad, saldo, minimo)
    LOOP
        INSERT INTO insumos (nombre, unidad, stock, stock_minimo)
        SELECT material.nombre, material.unidad, material.saldo, material.minimo
        WHERE NOT EXISTS (SELECT 1 FROM insumos WHERE lower(nombre) = lower(material.nombre))
        ON CONFLICT (lower(nombre)) WHERE activo = TRUE DO NOTHING
        RETURNING id INTO insumo;
        IF NOT FOUND THEN CONTINUE; END IF;

        INSERT INTO movimientos_stock (insumo_id, tipo, cantidad, motivo, stock_resultante, creado_en)
        VALUES (insumo, 'INGRESO', material.saldo + 5, 'Recepcion de compra', material.saldo + 5, now() - interval '2 days'),
               (insumo, 'EGRESO', 5, 'Salida para preparacion', material.saldo, now() - interval '1 day');
    END LOOP;
END
$demo$;

INSERT INTO historial_roles (cuenta, realizado_por, rol_anterior, rol_nuevo)
SELECT username, 'demo', 'USUARIO', 'QUIMICO'
FROM usuarios
WHERE username = 'demo_quimico' AND activo AND rol = 'QUIMICO'
  AND NOT EXISTS (
      SELECT 1 FROM historial_roles WHERE cuenta = 'demo_quimico' AND realizado_por = 'demo'
  );

COMMIT;
