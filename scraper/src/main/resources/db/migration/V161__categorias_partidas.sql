-- V161__categorias_partidas.sql
--
-- Six categories that mix different kinds of product are split, so a /picks card (it groups by categoria) ranks one kind of thing:
--   'Accesorio de Celular'          (celulares)         what 'Celular' held next to the phones: cases, chargers, power banks, stands, screen protectors, cables, parts.
--   'Insumo de Impresión'           (tecnologia)        ink, toner and filament, out of 'Impresión' (printers stay).
--   'Correa de Reloj'               (tecnologia)        watch straps, out of 'Reloj'.
--   'Pasta Térmica'                 (tecnologia)        thermal paste, out of 'Cooler'.
--   'Repuesto de Electrodoméstico'  (electrodomesticos) spare parts and accessories, out of 'Pequeño Electrodoméstico'.
--   'Soporte TV'                    (electrodomesticos) TV mounts, out of 'TV y Audio' (that sub was already electrodomesticos).
-- A new category is TWO changes: CorteDeCategoria produces it (after the sub is known: the sub decides the cut) and this migration inserts the row
-- that productos.categoria (fk_productos_categoria) accepts and the categoria_rubro row RubroResolver reads. The migration seeds vocabulary only:
-- it does NOT move a product. Rows move on the next scrape or POST /ml/renormalizar, which run the same Java code. Every sub the rows already
-- carry stays in sub_categoria (fk_productos_sub_categoria), and the origin categories keep their categoria_rubro rows.
--
-- 'Soporte TV' keeps the price index of 'TV y Audio' (the dollar): a mount still follows the dollar although its rubro deflates by IPC. The other five
-- have no index, like the categories they leave ('Celular' deflates by its rubro).
--
-- Chips (sub_categoria_chip): the accessory subs leave 'Celular' (only Smartphone stays) and become the chips of 'Accesorio de Celular'; the
-- Filamento, Tinta and Tóner chips of 'Impresión' move to 'Insumo de Impresión'; the Malla chip of 'Reloj' and the Pasta térmica chip of 'Cooler'
-- are dropped (the new categories have a single kind and no sub). Rolled back by the block in docs/DATABASE.md.
-- Re-runnable: every insert is ON CONFLICT, every delete is by key. One block, so each name is written once (Sonar S1192).
DO $v161$
DECLARE
    celular      CONSTANT text := 'Celular';
    acc_celular  CONSTANT text := 'Accesorio de Celular';
    impresion    CONSTANT text := 'Impresión';
    insumo       CONSTANT text := 'Insumo de Impresión';
    sin_sub      CONSTANT text := '';
BEGIN
    INSERT INTO categoria (nombre, indice) VALUES
        (acc_celular, NULL), (insumo, NULL), ('Correa de Reloj', NULL), ('Pasta Térmica', NULL),
        ('Repuesto de Electrodoméstico', NULL), ('Soporte TV', (SELECT indice FROM categoria WHERE nombre = 'TV y Audio'))
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro) VALUES
        (acc_celular, sin_sub, 'celulares'), (insumo, sin_sub, 'tecnologia'), ('Correa de Reloj', sin_sub, 'tecnologia'),
        ('Pasta Térmica', sin_sub, 'tecnologia'), ('Repuesto de Electrodoméstico', sin_sub, 'electrodomesticos'),
        ('Soporte TV', sin_sub, 'electrodomesticos')
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    DELETE FROM sub_categoria_chip
     WHERE (categoria, sub_categoria) IN (
        (celular, 'Funda'), (celular, 'Protector'), (celular, 'Cargador'), (celular, 'Batería Externa'),
        (celular, 'Cable'), (celular, 'Soporte'), (celular, 'Repuesto'),
        (impresion, 'filamento'), (impresion, 'tinta'), (impresion, 'toner'),
        ('Reloj', 'malla'), ('Cooler', 'pasta'));

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden) VALUES
        (acc_celular, 'Funda', 'Funda', 1), (acc_celular, 'Protector', 'Protector', 2), (acc_celular, 'Cargador', 'Cargador', 3),
        (acc_celular, 'Batería Externa', 'Batería Externa', 4), (acc_celular, 'Cable', 'Cable', 5),
        (acc_celular, 'Soporte', 'Soporte', 6), (acc_celular, 'Repuesto', 'Repuesto', 7),
        (insumo, 'tinta', 'Tinta', 1), (insumo, 'toner', 'Tóner', 2), (insumo, 'filamento', 'Filamento', 3)
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
END
$v161$;
