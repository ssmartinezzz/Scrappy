-- V163__subcategoria_hogar_casa_y_mascota.sql
--
-- Gives sub_categoria to nine more hogar categorias that had none (about 4,800 active rows): Toalla, Artículo de Limpieza,
-- Accesorio de Auto, Estantería, Accesorio de Baño, Parrilla, Accesorio para Mascota, Cama para Mascota and Máquina de
-- Jardín. The labels are the words Argentine retail uses (Toallón, Bajada de Cama, Kamado y Ahumador, Cortacerco y Podadora...).
-- The LEADING NOUN decides, as in V128-V131 and V162: CasaYMascotaSubcategoryResolver (Java) owns the rules; a name no rule claims
-- keeps an empty sub.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for
-- a sub that is not here, V151) and the chips of each categoria. It does NOT update a product: rows get their sub on the next scrape
-- or POST /ml/renormalizar, which run the same Java code. Rows that belong to ANOTHER categoria (bath mats and shower curtains in
-- Accesorio de Baño, pet beds in Accesorio para Mascota, rugs in Toalla) get no sub here (docs/KNOWN_ISSUES.md). Alfombra and Alimento para
-- Mascota are not seeded: Alfombra only reaches 43% from names without a catch-all default, Alimento para Mascota has two axes that both
-- reach the bar (animal, dry or wet) and the choice is the owner's.
--
-- One single-line literal, rows 'categoria|sub' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists (Bata) is kept; every insert is ON CONFLICT.
DO $v163$
DECLARE
    filas CONSTANT text := 'Toalla|Juego de Toallas;Toalla|Toalla de Baño;Toalla|Toalla de Playa y Microfibra;Toalla|Toallón;Toalla|Toalla de Mano y Rostro;Toalla|Bata;Toalla|Poncho;Toalla|Toalla de Piso y Alfombra de Baño;Artículo de Limpieza|Limpiador y Desinfectante;Artículo de Limpieza|Escoba y Cepillo;Artículo de Limpieza|Mopa y Trapeador;Artículo de Limpieza|Esponja y Paño;Artículo de Limpieza|Bolsas;Artículo de Limpieza|Balde y Secador;Artículo de Limpieza|Cabezal y Cabo;Artículo de Limpieza|Papel y Descartables;Artículo de Limpieza|Aromatizante y Ambiente;Artículo de Limpieza|Set de Limpieza;Artículo de Limpieza|Guantes;Artículo de Limpieza|Soporte y Organizador;Accesorio de Auto|Neumático y Rueda;Accesorio de Auto|Funda y Cubreasiento;Accesorio de Auto|Electrónica e Iluminación;Accesorio de Auto|Pulido y Carrocería;Accesorio de Auto|Inflador y Compresor;Accesorio de Auto|Limpieza y Aromatizante;Accesorio de Auto|Accesorio de Moto;Accesorio de Auto|Seguridad y Emergencia;Accesorio de Auto|Organizador y Portaequipaje;Accesorio de Auto|Soporte de Celular;Accesorio de Auto|Herramienta y Taller;Estantería|Repisa y Estante Flotante;Estantería|Cubos;Estantería|Estantería y Biblioteca;Estantería|Módulo y Rack;Estantería|Organizador y Carro;Estantería|Perchero;Accesorio de Baño|Set de Baño;Accesorio de Baño|Jabonera y Dispenser;Accesorio de Baño|Organizador y Repisa;Accesorio de Baño|Portacepillos y Vaso;Accesorio de Baño|Toallero y Perchero;Accesorio de Baño|Escobilla y Sopapa;Accesorio de Baño|Agarradera y Barra de Seguridad;Parrilla|Accesorio de Asado;Parrilla|Parrilla a Carbón y Leña;Parrilla|Fogón y Brasero;Parrilla|Kamado y Ahumador;Parrilla|Combustible y Ahumado;Parrilla|Parrilla Eléctrica;Parrilla|Parrilla a Gas;Accesorio para Mascota|Juguete;Accesorio para Mascota|Collar;Accesorio para Mascota|Arnés y Pretal;Accesorio para Mascota|Comedero y Bebedero;Accesorio para Mascota|Correa;Accesorio para Mascota|Transportadora y Mochila;Accesorio para Mascota|Higiene y Limpieza;Accesorio para Mascota|Ropa y Abrigo;Accesorio para Mascota|Contenedor de Alimento;Accesorio para Mascota|Adiestramiento y Seguridad;Cama para Mascota|Cama y Almohadón;Cama para Mascota|Colchoneta y Manta;Cama para Mascota|Cucha y Casa;Cama para Mascota|Moisés y Catre;Máquina de Jardín|Cortadora de Césped;Máquina de Jardín|Bordeadora y Desmalezadora;Máquina de Jardín|Motosierra y Electrosierra;Máquina de Jardín|Soplador y Aspiradora;Máquina de Jardín|Cortacerco y Podadora;Máquina de Jardín|Repuesto y Accesorio';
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
$v163$;
