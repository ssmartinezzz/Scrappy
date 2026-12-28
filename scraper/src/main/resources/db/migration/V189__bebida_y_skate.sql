-- V189__bebida_y_skate.sql
--
-- Two categorias asked for while reviewing the category eval set: ready-to-drink cans and bottles ('Bebida', powders stay in their supplement
-- categoria) and skateboards ('Patineta y Skate', previously read as Monopatín). Rows move on the next scrape or POST /ml/renormalizar.
-- Rolled back by the block in docs/DATABASE.md. Re-runnable.
INSERT INTO sub_categoria (nombre) VALUES ('Bebidas Proteicas'), ('Energizantes') ON CONFLICT (nombre) DO NOTHING;

WITH nueva (nombre, rubro) AS (VALUES ('Bebida', 'suplementos'), ('Patineta y Skate', 'deporte')),
     alta AS (INSERT INTO categoria (nombre) SELECT nombre FROM nueva ON CONFLICT (nombre) DO NOTHING)
INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
SELECT nombre, '', rubro FROM nueva
ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;
