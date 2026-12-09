-- V162__subcategoria_hogar_menaje.sql
--
-- Gives sub_categoria to ten hogar categorias that had none (about 10,500 active rows): Bazar, Decoración, Termo y Botella, Mesa,
-- Cortina, Caja y Canasto, Sillón, Cama, Grifería and Maceta (the one categoria whose sub is a MATERIAL, user decision 2026-12-08). The labels are the words Argentine retail uses (Vaso y Copa,
-- Sillón de Exterior, Cama Nido y Box, Canilla de Riego...). The LEADING NOUN decides, as in V128-V131: MenajeSubcategoryResolver
-- (Java) owns the rules; a name no rule claims keeps an empty sub.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for
-- a sub that is not here, V151) and the chips of each categoria. It does NOT update a product: rows get their sub on the next scrape
-- or POST /ml/renormalizar, which run the same Java code. Chairs, car seats and bathroom accessories that sit in Mesa, Sillón and
-- Grifería are misclassified rows of another categoria: they get no sub here (docs/KNOWN_ISSUES.md).
--
-- One single-line literal, rows 'categoria|sub' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists (Cocina) is kept; every insert is ON CONFLICT.
DO $v162$
DECLARE
    filas CONSTANT text := 'Bazar|Vaso y Copa;Bazar|Vajilla y Servicio;Bazar|Utensilio de Cocina;Bazar|Mate y Accesorios;Bazar|Molde y Asadera;Bazar|Sartén y Wok;Bazar|Contenedor y Frasco;Bazar|Olla y Cacerola;Bazar|Cuchillo;Bazar|Cubiertos;Bazar|Taza y Jarro;Bazar|Jarra y Botella;Decoración|Vela y Difusor;Decoración|Adorno Navideño;Decoración|Cuadro y Lámina;Decoración|Florero y Jarrón;Decoración|Portarretrato y Marco;Decoración|Reloj;Decoración|Adorno y Figura;Termo y Botella|Botella;Termo y Botella|Vaso y Taza;Termo y Botella|Termo;Termo y Botella|Bidón y Cantimplora;Mesa|Juego de Comedor;Mesa|Mesa de Comedor;Mesa|Mesa Plegable y de Exterior;Mesa|Mesa Ratona;Mesa|Mesada;Mesa|Mesa Auxiliar;Mesa|Mesa Infantil;Cortina|Cortina Roller;Cortina|Barral y Accesorio;Cortina|Cortina de Baño;Cortina|Cortina de Tela;Cortina|Persiana;Caja y Canasto|Canasto;Caja y Canasto|Caja Organizadora;Caja y Canasto|Cesto y Tacho;Caja y Canasto|Organizador y Carro;Sillón|Butaca y Sillón Individual;Sillón|Sofá;Sillón|Sillón de Exterior;Sillón|Futón y Sofá Cama;Sillón|Puff;Sillón|Sillón Esquinero;Cama|Sommier y Colchón;Cama|Cama y Plataforma;Cama|Cama Nido y Box;Cama|Base de Sommier;Cama|Cama Infantil;Grifería|Lavatorio y Bañera;Grifería|Cocina;Grifería|Ducha;Grifería|Bidet;Grifería|Repuesto de Grifería;Grifería|Canilla de Riego;Maceta|Plástico;Maceta|Cerámica;Maceta|Fibrocemento;Maceta|Barro y Terracota;Maceta|Metal;Maceta|Fibra de Vidrio;Maceta|Fibra Natural y Ratán;Maceta|Madera';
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
$v162$;
