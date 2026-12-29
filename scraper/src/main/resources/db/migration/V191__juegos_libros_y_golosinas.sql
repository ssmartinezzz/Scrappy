-- V191__juegos_libros_y_golosinas.sql
--
-- 'Rompecabezas' becomes a categoria split by piece count, and 'Juego de Mesa', 'Libro' and 'Alimentos' get their subs. 'Golosinas' (licensed
-- candy) belongs to juguetes while the rest of 'Alimentos' stays in suplementos. The rules live in JuegosYLibrosSubcategoryResolver; a
-- store leaf that names one sub is the fallback when the product name says nothing.
-- Products move on the next scrape or POST /ml/renormalizar. Rolled back by the block in docs/DATABASE.md. Re-runnable.
INSERT INTO categoria (nombre) VALUES ('Rompecabezas') ON CONFLICT (nombre) DO NOTHING;

SELECT sembrar_subcategorias('Rompecabezas|Hasta 100 Piezas;Rompecabezas|101 a 500 Piezas;Rompecabezas|501 a 1000 Piezas;Rompecabezas|1001 a 2000 Piezas;Rompecabezas|Más de 2000 Piezas;Rompecabezas|Rompecabezas 3D|3D;Juego de Mesa|Cartas;Juego de Mesa|Clásicos;Juego de Mesa|Estrategia;Juego de Mesa|Destreza;Juego de Mesa|Ingenio;Juego de Mesa|Preguntas y Trivia;Juego de Mesa|Dibujo y Palabras;Juego de Mesa|Infantil y Memoria;Juego de Mesa|Adultos;Juego de Mesa|Mesa de Juego;Juego de Mesa|Naipes y Póker;Juego de Mesa|Expansiones;Libro|Manga;Libro|Cómic;Libro|Novela;Libro|Autoayuda;Libro|Negocios y Finanzas;Libro|Filosofía;Libro|Salud;Libro|Arte y Guías;Libro|Infantil y Actividades;Alimentos|Golosinas');

INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
SELECT split_part(f.fila, '|', 1), split_part(f.fila, '|', 2), r.clave
  FROM rubro r, regexp_split_to_table('Rompecabezas|;Alimentos|Golosinas', ';') AS f(fila)
 WHERE r.clave = 'juguetes'
ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

WITH grupo (categoria, sub, hojas) AS (VALUES
        ('Rompecabezas', NULL, 'elmundodeljuguete:49 fravega:1001107'),
        ('Juego de Mesa', 'Preguntas y Trivia', 'elmundodeljuguete:50'),
        (NULL, 'Estrategia', 'elmundodeljuguete:51'),
        (NULL, 'Clásicos', 'elmundodeljuguete:52'),
        (NULL, 'Cartas', 'fravega:1001106'),
        (NULL, 'Infantil y Actividades', 'elmundodeljuguete:34')),
     hoja AS (SELECT categoria, sub, split_part(h, ':', 1) AS sitio_key, split_part(h, ':', 2)::int AS origen_id
                FROM grupo, regexp_split_to_table(hojas, ' ') AS h)
UPDATE sitio_categoria s SET categoria = coalesce(h.categoria, s.categoria), sub_categoria = h.sub
  FROM hoja h
 WHERE s.sitio_key = h.sitio_key AND s.origen_id = h.origen_id;
