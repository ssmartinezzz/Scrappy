-- V166__subcategoria_juguetes.sql
--
-- Gives sub_categoria to two juguetes categorias that had none: Artículo de Bebé (14 types: Cochecito y Coche, Cuna y Corralito,
-- Chupete y Tetina, Andador y Caminador...) and Figura Coleccionable (6 types: Amiibo, Blind Box y Miniatura, Estatua y Diorama...). The
-- LEADING NOUN decides, as in V128-V131 and V162-V165: ArticuloDeBebeSubcategoryResolver and FiguraColeccionableSubcategoryResolver (Java)
-- own the rules; a name no rule claims keeps an empty sub, there is no catch-all. The franchise and the toy brand stay in
-- producto_attr_juguete (F7): the sub is the TYPE of product.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for a
-- sub that is not here, V151) and the chips of each categoria. It does NOT update a product: rows get their sub on the next scrape or
-- POST /ml/renormalizar, which run the same Java code. Juguete (64% of active rows with a sub even counting what a franchise-led name
-- hides), Peluche (68% by size, 25% by type) and Juego de Mesa (65%) are not seeded: none reaches 80% from the names alone
-- (docs/KNOWN_ISSUES.md).
--
-- One single-line literal, rows 'categoria|sub' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists is kept; every insert is ON CONFLICT.
DO $v166$
DECLARE
    filas CONSTANT text := 'Artículo de Bebé|Cochecito y Coche;Artículo de Bebé|Cuna y Corralito;Artículo de Bebé|Chupete y Tetina;Artículo de Bebé|Andador y Caminador;Artículo de Bebé|Mamadera y Alimentación;Artículo de Bebé|Lactancia;Artículo de Bebé|Pañales y Cambiador;Artículo de Bebé|Monitor y Baby Call;Artículo de Bebé|Gimnasio y Juego;Artículo de Bebé|Higiene y Cuidado;Artículo de Bebé|Huevito y Silla de Auto;Artículo de Bebé|Seguridad del Hogar;Artículo de Bebé|Accesorio de Cochecito;Artículo de Bebé|Mecedora y Hamaca;Figura Coleccionable|Amiibo;Figura Coleccionable|Figura Mini de Videojuego;Figura Coleccionable|Blind Box y Miniatura;Figura Coleccionable|Figura Articulada;Figura Coleccionable|Figura de Premio;Figura Coleccionable|Estatua y Diorama';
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
$v166$;
