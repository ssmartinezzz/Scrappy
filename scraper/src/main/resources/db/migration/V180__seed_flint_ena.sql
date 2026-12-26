INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES
    ('Flint', 'flint', 'flint',   false, NULL, 'config'),
    ('ENA',   'ena',   'shopify', false, NULL, 'config')
ON CONFLICT (nombre) DO NOTHING;

WITH propias (nombre) AS (
    VALUES ('Flint'), ('ENA')
), marcas AS (
    INSERT INTO marca (nombre) SELECT nombre FROM propias
    ON CONFLICT DO NOTHING
)
UPDATE sitio s SET monomarca = true, rubro_por_defecto = 'suplementos'
FROM propias p WHERE s.nombre = p.nombre;
