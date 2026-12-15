-- V175__categorias_corbata_y_body.sql
--
-- Two garment categories that had nowhere to go (user decision 2026-12-15): Corbata (corbata, corbatín, moño) and Body (body, bodysuit,
-- leotardo). PrendaLider (Java) owns the rules: the leading noun of the name decides. The migration seeds vocabulary only, the categoria row
-- that fk_productos_categoria needs and the rubro RubroResolver reads. It does not move a product: rows move on the next scrape or
-- POST /ml/renormalizar, which run the same Java code. Rolled back by the block in docs/DATABASE.md. Re-runnable.
INSERT INTO categoria (nombre) VALUES ('Corbata'), ('Body')
ON CONFLICT (nombre) DO NOTHING;

INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
SELECT nombre, '', 'indumentaria' FROM unnest(ARRAY['Corbata', 'Body']) AS nombre
ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;
