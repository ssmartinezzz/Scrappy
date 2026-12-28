-- V184__muebles_de_exterior.sql
--
-- Indoor and outdoor furniture stop sharing a categoria. New categorias (rubro hogar): 'Mesa de Exterior', 'Silla de Exterior',
-- 'Sillón de Exterior', 'Juego de Jardín' (subs Comedor, Living, Bistró) and 'Juego de Comedor' (out of 'Mesa'). 'Silla' gains the sub
-- 'Banqueta y Taburete'. Java (AmbienteDeMuebles) produces them from the site route and the name; this migration seeds vocabulary only and
-- does NOT move a product: rows move on the next scrape or POST /ml/renormalizar. The chips of the subs that stop existing are removed; their
-- sub_categoria rows stay because products still carry them until then. Rolled back by the block in docs/DATABASE.md.
-- Re-runnable: every insert is ON CONFLICT, every delete is by key.
DO $v184$
DECLARE
    nuevas   CONSTANT text[] := string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';');
    silla    CONSTANT text := 'Silla';
    banqueta CONSTANT text := 'Banqueta y Taburete';
    juego    CONSTANT text := 'Juego de Jardín';
    hogar    CONSTANT text := 'hogar';
    ambientes CONSTANT text[] := string_to_array('Comedor;Living;Bistró', ';');
BEGIN
    INSERT INTO categoria (nombre, indice)
    SELECT n.nombre, NULL FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
    SELECT n.nombre, '', hogar FROM unnest(nuevas) AS n (nombre)
    UNION ALL SELECT silla, banqueta, hogar
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    INSERT INTO sub_categoria (nombre)
    SELECT unnest(ambientes || banqueta)
    ON CONFLICT (nombre) DO NOTHING;

    DELETE FROM sub_categoria_chip
     WHERE (categoria, sub_categoria) IN (
        ('Mesa', 'Juego de Comedor'), ('Mesa', 'Mesa Plegable y de Exterior'), ('Sillón', 'Sillón de Exterior'));

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden) VALUES
        (silla, banqueta, banqueta, 4), (silla, 'infantil', 'Infantil', 5)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT juego, a.sub, a.sub, a.orden FROM unnest(ambientes) WITH ORDINALITY AS a (sub, orden)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v184$;
