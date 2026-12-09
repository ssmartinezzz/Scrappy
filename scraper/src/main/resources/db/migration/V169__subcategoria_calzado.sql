-- V169__subcategoria_calzado.sql
--
-- Gives sub_categoria to two calzado categorias whose names carry the product TYPE in at least 80% of their active rows: Botines (the
-- ground the stud pattern is made for: campo, césped sintético, futsal) and Ojotas (ojota, slide, sandalia, clog). The sport is not a sub
-- (it lives in productos.deporte) and the model line (Phantom, Predator, Havaianas) is an attribute, not a sub. CalzadoSubcategoryResolver
-- (Java) owns the rules; Botines moves out of SUBCATEG_TIER1 into it, where the artificial-grass rows that the old rule sent to campo go to
-- césped sintético. A name no rule claims keeps an empty sub, there is no catch-all.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for a sub that is
-- not here, V151) and the chips of both categorias. It does NOT update a product: rows get their sub on the next scrape or
-- POST /ml/renormalizar, which run the same Java code. Pantalón, Short, Calza, Bermuda, Malla, Medias, the four Zapatilla categorias, Sneaker,
-- Mochila, Bolso, Gorra, Guantes, Lentes and Accesorio Deportivo are not seeded: none reaches 80% from the names alone
-- (docs/KNOWN_ISSUES.md).
--
-- One single-line literal, rows 'categoria|sub|chip label' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists (campo, futsal) is kept; every insert is ON CONFLICT.
DO $v169$
DECLARE
    filas CONSTANT text := 'Botines|campo|Campo;Botines|césped sintético|Césped sintético;Botines|futsal|Futsal;Ojotas|ojota|Ojota;Ojotas|slide|Slide;Ojotas|sandalia|Sandalia;Ojotas|clog|Clog y zueco';
BEGIN
    INSERT INTO sub_categoria (nombre)
    SELECT DISTINCT split_part(f.fila, '|', 2)
      FROM unnest(string_to_array(filas, ';')) AS f(fila)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT split_part(f.fila, '|', 1), split_part(f.fila, '|', 2), split_part(f.fila, '|', 3),
           ((SELECT coalesce(max(k.orden), 0) FROM sub_categoria_chip k WHERE k.categoria = split_part(f.fila, '|', 1))
            + row_number() OVER (PARTITION BY split_part(f.fila, '|', 1) ORDER BY f.orden))::smallint
      FROM unnest(string_to_array(filas, ';')) WITH ORDINALITY AS f(fila, orden)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v169$;
