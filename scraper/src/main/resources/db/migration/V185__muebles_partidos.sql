-- V185__muebles_partidos.sql
--
-- 'Mueble' mixed kitchen furniture, TV racks, nightstands, dressers, bookcases, sideboards and shoe cabinets, so one /picks card ranked them
-- together. Each becomes its own categoria (rubro hogar): 'Mueble de Cocina' (subs Cocina Modular, Alacena, Bajo Mesada, Despensero, Mesada,
-- Portahorno), 'Rack de TV', 'Mesa de Luz', 'Cómoda y Chifonier', 'Biblioteca', 'Vajillero y Aparador' and 'Zapatero'. 'Mueble' keeps the
-- remainder. Java (UbicacionDeMuebles, then CorteDeCategoria) moves the rows, on the next scrape or POST /ml/renormalizar; this migration seeds
-- vocabulary only. The chips of 'Mueble' and the Mesada chip of 'Mesa' are removed; their sub_categoria rows stay. Rolled back by the block in
-- docs/DATABASE.md. Re-runnable: every insert is ON CONFLICT, every delete is by key.
DO $v185$
DECLARE
    cocina CONSTANT text := 'Mueble de Cocina';
    nuevas CONSTANT text[] := string_to_array(
        'Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';');
    subs   CONSTANT text[] := string_to_array('Cocina Modular;Alacena;Bajo Mesada;Despensero;Mesada;Portahorno', ';');
BEGIN
    INSERT INTO categoria (nombre, indice)
    SELECT n.nombre, NULL FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
    SELECT n.nombre, '', 'hogar' FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    INSERT INTO sub_categoria (nombre)
    SELECT unnest(subs)
    ON CONFLICT (nombre) DO NOTHING;

    DELETE FROM sub_categoria_chip
     WHERE categoria = 'Mueble' OR (categoria, sub_categoria) = ('Mesa', 'Mesada');

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT cocina, s.sub, s.sub, s.orden FROM unnest(subs) WITH ORDINALITY AS s (sub, orden)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v185$;
