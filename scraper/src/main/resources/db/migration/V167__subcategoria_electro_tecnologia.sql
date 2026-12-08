-- V167__subcategoria_electro_tecnologia.sql
--
-- Gives sub_categoria to the electro / tecnología categorias that were wide and mostly without one: Aspiradora (6 types: Vertical e
-- Inalámbrica, Robot, Polvo y Agua e Industrial...), Ventilador (6: De Techo, De Pie, Turbo e Industrial...) and Aire Acondicionado
-- (Split, Ventana, Portátil), and extends the subs that Cámara and Cable already had (they only described a feature on part of the
-- catalog) until each one covers at least 80% of its active rows. Monitor (62%) and Gabinete (34%) are not extended: the only subs that
-- are product kinds (portátil, ultrawide, Mid Tower) fall far below 80%, and resolution, glass and RGB are specs, not types. The LEADING NOUN decides, as in V162-V166:
-- AireVentiladorAspiradoraSubcategoryResolver (Java) owns the rules of the three new trees and SubsDeAmpliacion (Java) the extra rules
-- of the two extended ones, which only apply when the old rule of the categoria matched nothing, so a row that already had a sub keeps
-- it. A name no rule claims keeps an empty sub, there is no catch-all.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for a sub that is
-- not here, V151) and the chips of each categoria, appended after the chips the extended categorias already had. It does NOT update a product:
-- rows get their sub on the next scrape or POST /ml/renormalizar, which run the same Java code. Organización (66% at best), Libro (58%), Monitor and Gabinete are
-- not seeded: none reaches 80% from the names alone (docs/KNOWN_ISSUES.md).
--
-- One single-line literal, rows 'categoria|sub|chip label' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists is kept; every insert is ON CONFLICT.
DO $v167$
DECLARE
    filas CONSTANT text := 'Aspiradora|Vertical e Inalámbrica|Vertical e Inalámbrica;Aspiradora|Robot|Robot;Aspiradora|Polvo y Agua e Industrial|Polvo y Agua e Industrial;Aspiradora|Trineo y Ciclónica|Trineo y Ciclónica;Aspiradora|De Mano y Portátil|De Mano y Portátil;Aspiradora|Limpia Tapizados|Limpia Tapizados;Ventilador|De Techo|De Techo;Ventilador|De Pie|De Pie;Ventilador|Turbo e Industrial|Turbo e Industrial;Ventilador|De Mesa y Escritorio|De Mesa y Escritorio;Ventilador|De Pared|De Pared;Ventilador|Portátil y USB|Portátil y USB;Aire Acondicionado|Split|Split;Aire Acondicionado|Ventana|Ventana;Aire Acondicionado|Portátil|Portátil;Cámara|Seguridad|Seguridad;Cámara|Acción y 360|Acción y 360;Cámara|Digital y Fotográfica|Digital y Fotográfica;Cámara|Instantánea|Instantánea;Cable|audio|Audio;Cable|Tipo C y Lightning|Tipo C y Lightning;Cable|Cable de Red|Cable de Red;Cable|Interno de PC|Interno de PC';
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
$v167$;
