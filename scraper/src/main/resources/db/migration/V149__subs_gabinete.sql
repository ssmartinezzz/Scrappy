DO $v149$
DECLARE
    acentos     CONSTANT text := 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ';
    sin_acentos CONSTANT text := 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN';
    caja        CONSTANT text := 'Gabinete';
    ventilador  CONSTANT text := 'Cooler';
    mueve       CONSTANT text := '^(?!.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) ) (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:cooler )?(?:ventiladores|ventilador|fans|fan) ';
    reglas      CONSTANT text := '1~Con fuente~^(?!.* (?:s|sin|solo|sfx) (?:fuente|psu) )(?=.* (?:fuente|psu|[0-9]{3,4} ?w) )'
                              || ';2~Panorámico~ (?:panoramic[oa]?s?|panorama|pano|pecera|dual chamber|doble camara|vista|view) '
                              || ';3~Mini / Micro~^(?!.* (?:teclado|keyboard) )(?=.* (?:mini itx|itx|micro atx|matx|m atx|mini tower|mini|micro) )'
                              || ';4~Full Tower~ (?:full tower|e atx|eatx) '
                              || ';5~Airflow / Mesh~ (?:mesh|airflow) ';
BEGIN
    WITH tok AS (
        SELECT p.url, COALESCE(s.rubro_forzado, '') AS forzado,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
          LEFT JOIN sitio s ON s.sitio_key = p.sitio_key
         WHERE p.categoria = caja AND p.bloqueado_por IS NULL
    )
    UPDATE productos p
       SET categoria = ventilador,
           sub_categoria = 'gabinete',
           rubro = CASE WHEN k.forzado <> '' THEN p.rubro
                        ELSE COALESCE((SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = ventilador AND cr.sub_categoria = 'gabinete'),
                                      (SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = ventilador AND cr.sub_categoria = ''),
                                      p.rubro) END
      FROM tok k
     WHERE p.url = k.url AND k.t ~ mueve AND k.t ~ ' gabinete ';

    WITH regla AS (
        SELECT split_part(f.fila, '~', 1)::int AS prioridad, split_part(f.fila, '~', 2) AS sub, split_part(f.fila, '~', 3) AS re
          FROM unnest(string_to_array(reglas, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
         WHERE p.categoria = caja AND p.bloqueado_por IS NULL AND p.sub_categoria = ''
    ), nueva AS (
        SELECT k.url, (SELECT r.sub FROM regla r WHERE k.t ~ r.re ORDER BY r.prioridad LIMIT 1) AS sub
          FROM tok k
    )
    UPDATE productos p
       SET sub_categoria = n.sub
      FROM nueva n
     WHERE p.url = n.url AND n.sub IS NOT NULL;
END
$v149$;
