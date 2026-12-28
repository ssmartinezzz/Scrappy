-- V186__electrodomesticos_partidos.sql
--
-- 'Pequeño Electrodoméstico', 'Cocina y Horno', 'Heladera', 'Lavarropas' and 'Campana y Extractor' each mixed several products, so one /picks card
-- ranked them together. Each product becomes its own categoria; the original keeps the remainder. All are electrodomesticos except
-- 'Cuidado Personal' (hair dryers, straighteners, shavers, epilators), which is belleza like 'Salud'. 'Calefactor' gains the subs
-- Salamandra y Leña, Hogar a Gas, Tiro Natural, Toallero and Eléctrico. Java (CorteDeElectro) moves the rows, on the next scrape or
-- POST /ml/renormalizar; this migration seeds vocabulary only. The chips of the subs that became a categoria are removed; their sub_categoria
-- rows stay. Rolled back by the block in docs/DATABASE.md. Re-runnable: every insert is ON CONFLICT, every delete is by key.
DO $v186$
DECLARE
    calefactor CONSTANT text := 'Calefactor';
    pequeno    CONSTANT text := 'Pequeño Electrodoméstico';
    nuevas     CONSTANT text[] := string_to_array(
        'Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;'
        || 'Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;'
        || 'Purificador de Cocina;Extractor', ';');
    hojas      CONSTANT text := 'Cafetera>Express;Cafetera>Cápsulas;Cafetera>Filtro;Cafetera>Molinillo;Cafetera>Espumador;'
        || 'Licuadora y Procesadora>Licuadora;Licuadora y Procesadora>Procesadora;Licuadora y Procesadora>Exprimidor y Juguera;'
        || 'Licuadora y Procesadora>Picadora;Batidora y Mixer>Batidora de Mano;Batidora y Mixer>Batidora de Pie;Batidora y Mixer>Mixer;'
        || 'Tostadora y Sandwichera>Tostadora;Tostadora y Sandwichera>Sandwichera;Tostadora y Sandwichera>Waflera;'
        || 'Cuidado Personal>Secador de Pelo;Cuidado Personal>Planchita y Rizador;Cuidado Personal>Afeitadora y Cortadora;'
        || 'Cuidado Personal>Depiladora;Plancha y Costura>Plancha de Ropa;Plancha y Costura>Máquina de Coser;'
        || 'Balanza>Cocina;Balanza>Personal;Balanza>Comercial;Cava y Exhibidora>Cava;Cava y Exhibidora>Exhibidora;'
        || 'Lavarropas>Lavarropas;Lavarropas>Lavasecarropas;Calefactor>Salamandra y Leña;Calefactor>Hogar a Gas;Calefactor>Tiro Natural;'
        || 'Calefactor>Toallero;Calefactor>Eléctrico';
BEGIN
    INSERT INTO categoria (nombre, indice)
    SELECT n.nombre, NULL FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
    SELECT n.nombre, '', CASE n.nombre WHEN 'Cuidado Personal' THEN 'belleza' ELSE 'electrodomesticos' END
      FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    INSERT INTO sub_categoria (nombre)
    SELECT DISTINCT split_part(h, '>', 2) FROM unnest(string_to_array(hojas, ';')) AS h
    ON CONFLICT (nombre) DO NOTHING;

    DELETE FROM sub_categoria_chip
     WHERE (categoria = pequeno AND sub_categoria <> 'Accesorio y Repuesto')
        OR categoria = ANY (string_to_array('Cocina y Horno;Heladera;Lavarropas', ';'));

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT split_part(h.hoja, '>', 1), split_part(h.hoja, '>', 2), split_part(h.hoja, '>', 2),
           row_number() OVER (PARTITION BY split_part(h.hoja, '>', 1) ORDER BY h.posicion)
           + CASE split_part(h.hoja, '>', 1) WHEN calefactor THEN 7 ELSE 0 END
      FROM unnest(string_to_array(hojas, ';')) WITH ORDINALITY AS h (hoja, posicion)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v186$;
