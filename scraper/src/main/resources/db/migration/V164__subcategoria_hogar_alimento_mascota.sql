-- V164__subcategoria_hogar_alimento_mascota.sql
--
-- Gives Alimento para Mascota (about 790 active rows) its sub level, by ANIMAL: Perro and Gato (user decision 2026-12-08: by animal).
-- V163 left the categoria unseeded because it had two axes that both reach the bar (animal, dry or wet) and the choice was the
-- owner's. CasaYMascotaSubcategoryResolver (Java) owns the rules: the animal comes from its word (perro, gato, kitten, cachorro,
-- puppy) or from a brand or line only one animal eats (Whiskas, Cat Chow, Pedigree, Golocan, Indoor...). A name with no animal, or
-- with both, keeps an empty sub: there is no catch-all. Cachorro and Gatito are NOT subs: a puppy is a Perro and a kitten a Gato,
-- and no other animal (bird, fish, rodent) is material in the data.
--
-- This migration seeds VOCABULARY only (sub_categoria rows and chips); products get their sub on the next scrape or
-- POST /ml/renormalizar, which run the same Java code. Same single-line literal and ON CONFLICT inserts as V162 and V163.
DO $v164$
DECLARE
    filas CONSTANT text := 'Alimento para Mascota|Perro;Alimento para Mascota|Gato';
BEGIN
    INSERT INTO sub_categoria (nombre)
    SELECT DISTINCT split_part(f.fila, '|', 2)
      FROM unnest(string_to_array(filas, ';')) AS f(fila)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT split_part(f.fila, '|', 1), split_part(f.fila, '|', 2), split_part(f.fila, '|', 2),
           (row_number() OVER (PARTITION BY split_part(f.fila, '|', 1) ORDER BY f.orden))::smallint
      FROM unnest(string_to_array(filas, ';')) WITH ORDINALITY AS f(fila, orden)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v164$;
