-- V190__mate_valija_casco_dock.sql
--
-- Four categorias asked for while labelling the per-site eval sets: 'Mate' (promoted from the Bazar sub 'Mate y Accesorios'), 'Valija',
-- 'Casco' and 'Dock y Hub'. The store leaves that hold only one of them point at it, the leaf of mate
-- cushions goes to 'Almohadón' and the one of tablet accessories to 'Accesorio de Celular'.
-- Products move on the next scrape or POST /ml/renormalizar. Rolled back by the block in docs/DATABASE.md. Re-runnable.
WITH nueva (nombre, rubro) AS (VALUES ('Mate', 'hogar'), ('Valija', 'indumentaria'), ('Casco', 'deporte'), ('Dock y Hub', 'tecnologia')),
     alta AS (INSERT INTO categoria (nombre) SELECT nombre FROM nueva ON CONFLICT (nombre) DO NOTHING)
INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
SELECT nombre, '', rubro FROM nueva
ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

WITH grupo (destino, hojas) AS (VALUES
        ('Valija', 'oncity:535 fravega:1000636 dexter:203832457'),
        ('Casco', 'fravega:1001211 cetrogar:205'),
        ('Dock y Hub', 'fravega:1000870'),
        ('Accesorio de Celular', 'samsung:137'),
        ('Almohadón', 'tazasrayuela:4406548')),
     hoja AS (SELECT destino, split_part(h, ':', 1) AS sitio_key, split_part(h, ':', 2)::int AS origen_id
                FROM grupo, regexp_split_to_table(hojas, ' ') AS h)
UPDATE sitio_categoria s SET categoria = h.destino, sub_categoria = NULL
  FROM hoja h
 WHERE s.sitio_key = h.sitio_key AND s.origen_id = h.origen_id;
