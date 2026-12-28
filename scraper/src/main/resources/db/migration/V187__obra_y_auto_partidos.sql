-- V187__obra_y_auto_partidos.sql
--
-- 'Iluminación' mixed indoor lamps, bulbs, floodlights, outdoor lighting and fittings, and 'Accesorio de Auto' mixed tyres with accessories.
-- Each becomes its own categoria and the original keeps the remainder; the new lighting ones are construccion and 'Neumático' is hogar. Outdoor
-- lamps follow the route-or-name reading of the furniture split. 'Accesorio de Pintura', 'Sanitario' and 'Artículo de Camping' gain subs. Java
-- (CorteDeProducto, ReubicacionPorNombre) moves the rows, on the next scrape or POST /ml/renormalizar; this migration seeds vocabulary only.
-- The 'Iluminación' chips are removed; their sub_categoria rows stay. Rolled back by the block in docs/DATABASE.md. Re-runnable.
DO $v187$
DECLARE
    iluminacion CONSTANT text := 'Iluminación';
    neumatico   CONSTANT text := 'Neumático';
    nuevas      CONSTANT text[] := string_to_array(
        'Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';');
    hojas       CONSTANT text := 'Lámpara y Aplique>Colgante;Lámpara y Aplique>Plafón;Lámpara y Aplique>Aplique;Lámpara y Aplique>Velador;'
        || 'Lámpara y Aplique>Lámpara de Pie;Lámpara y Aplique>Spot;Lámpara y Aplique>Panel y Listón;'
        || 'Iluminación de Exterior>Farol;Iluminación de Exterior>Estaca;Iluminación de Exterior>Guirnalda;Iluminación de Exterior>Tortuga;'
        || 'Iluminación de Exterior>Solar;Iluminación de Exterior>Aplique;'
        || 'Tira LED y Accesorio de Iluminación>Tira;Tira LED y Accesorio de Iluminación>Fuente y Driver;'
        || 'Tira LED y Accesorio de Iluminación>Portalámpara;Tira LED y Accesorio de Iluminación>Riel;'
        || 'Neumático>Cubierta;Neumático>Cámara;Neumático>Llanta y Rueda;'
        || 'Accesorio de Pintura>Pincel y Pinceleta;Accesorio de Pintura>Rodillo;Accesorio de Pintura>Bandeja y Kit;'
        || 'Accesorio de Pintura>Cinta y Protección;Accesorio de Pintura>Stencil;'
        || 'Sanitario>Inodoro y Bidet;Sanitario>Lavatorio;Sanitario>Asiento y Tapa;Sanitario>Repuesto de Depósito;Sanitario>Válvula y Cabezal;'
        || 'Artículo de Camping>Linterna;Artículo de Camping>Colchón y Colchoneta;Artículo de Camping>Cocina de Camping;'
        || 'Artículo de Camping>Hamaca;Artículo de Camping>Pesca;Artículo de Camping>Herramienta';
BEGIN
    INSERT INTO categoria (nombre, indice)
    SELECT n.nombre, NULL FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
    SELECT n.nombre, '', CASE n.nombre WHEN neumatico THEN 'hogar' ELSE 'construccion' END
      FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    INSERT INTO sub_categoria (nombre)
    SELECT DISTINCT split_part(h, '>', 2) FROM unnest(string_to_array(hojas, ';')) AS h
    ON CONFLICT (nombre) DO NOTHING;

    DELETE FROM sub_categoria_chip WHERE categoria = iluminacion;

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT split_part(h.hoja, '>', 1), split_part(h.hoja, '>', 2), split_part(h.hoja, '>', 2),
           row_number() OVER (PARTITION BY split_part(h.hoja, '>', 1) ORDER BY h.posicion)
      FROM unnest(string_to_array(hojas, ';')) WITH ORDINALITY AS h (hoja, posicion)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v187$;
