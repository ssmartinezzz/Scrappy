-- V146__subs_profundidad_tecnologia_y_oficina.sql
--
-- Deeper /picks for technology and office: new subs for five categories, written over the stored rows with the SAME rules the Java
-- resolvers apply (SubsPorNombre, HardwareSubcategoryResolver.combo and the last 'comedor' entry of the Silla tier in
-- SubcategoryResolver), so a later renormalizar writes what this writes. Only a blank sub is filled (Impresión also takes over the
-- 'impresora' rows that are really 3D printers or their supplies); a row with any other sub, and a row locked by hand
-- (bloqueado_por), is never touched. Active and inactive rows alike.
--   Webcam                  4k | 2k | full hd | hd: the resolution the name says (highest first), else a model whose spec is a fact.
--   Impresión               filamento (leads with filamento / resina / pla / petg ..., or names its material) | impresora 3d.
--   Librería                Cartuchera | Carpeta (and bibliorato) | Cuaderno | Agenda | Arte | Marcador y Lápiz, the first noun wins.
--   Combo de Actualización  am4 | am5 | lga1700 | lga1851: the socket in the name, else the CPU model, else the chipset
--                           (same regexes as V103; a socket outside the four, am3 / lga1200 / lga1151, stops the search and stays blank).
--   Silla                   comedor for a blank-sub chair whose name carries a dining-chair material or sale word (plástica,
--                           madera, tapizada, apilable, nórdica, metal ...). Those words come after every old entry, so no chair
--                           that had a sub changes. On a site with no forced rubro the chair is hogar, as V118 does for
--                           comedor / exterior / infantil; a forced site keeps its rubro.
-- categoria_rubro needs no row: RubroResolver falls back to the category row for a sub that has none.
-- The rules are one ';'-joined literal, one rule per piece (categoria~prioridad~sub~regex); first match of a category wins in
-- prioridad order, '*' is a stop. The regexes are the same text as the Java over the same tokens (the name lower-cased, accent-folded,
-- every run of non [a-z0-9] one space, space-padded); the Silla words match as ' word ' in ' name ' with the punctuation kept,
-- like the Java tier. Re-runnable: a second run finds nothing to change. The V40 trigger bumps catalog_version once at COMMIT. No
-- ALTER TABLE on productos, so the SET CONSTRAINTS flush of V112 is not needed. One block, so the names are written once (Sonar S1192).
DO $v146$
DECLARE
    acentos      CONSTANT text := 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ';
    sin_acentos  CONSTANT text := 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN';
    reglas       CONSTANT text := 'Webcam~1~4k~ (?:4k|uhd|ultra hd|2160p) ;Webcam~2~2k~ (?:2k|qhd|1440p|2592x1944) ;Webcam~3~full hd~ (?:fhd|full hd|1080p|1080) ;Webcam~4~hd~ (?:hd|720p) ;Webcam~5~full hd~ (?:c920s?|c922|brio (?:100|300|500)|streamcam) ;Webcam~6~hd~ (?:c270|c505) ;Impresión~7~filamento~^ (?:(?:pack|kit|combo|set|reacondicionado|recarga|x|[0-9]+) )*(?:filamentos?|resinas?|pla|petg|abs|tpu|ecofila) ;Impresión~8~impresora 3d~ (?:impresoras? 3d|3d printers?) ;Impresión~9~filamento~ (?:pla|petg|tpu) ;Impresión~10~impresora 3d~^ (?:creality|bambu ?lab|bambulab|anycubic|elegoo|artillery|flashforge|sovol|qidi|prusa|snapmaker) (?:ender|k1|k2|sparkx|kobra|photon|mars|saturn|neptune|centauri|a1|p1[sp]|p2s|x1c?|h2[sdc]) ;Librería~11~Cartuchera~ (?:cartucheras?|canoplas?) ;Librería~12~Carpeta~ (?:carpetas?|biblioratos?) ;Librería~13~Cuaderno~ (?:cuadernos?|cuadernillos?|libretas?|libretitas?|anotador(?:es)?|blocks?|abc) ;Librería~14~Agenda~ (?:agendas?|planners?|planificador(?:es)?) ;Librería~15~Arte~ (?:temperas?|acuarelas?|pinceles|pincel|pinturas?|plastilinas?|masa para modelar|arte|scrapbook) ;Librería~16~Marcador y Lápiz~ (?:marcador(?:es)?|resaltador(?:es)?|lapiz|lapices|ecolapices|lapiceras?|boligrafos?|biromes?|fibras?|fibrones?|microfibras?|crayones?|(?:set|caja|estuche) (?:de )?colores) ;Combo de Actualización~17~am5~ am5 ;Combo de Actualización~18~am4~ am4 ;Combo de Actualización~19~*~ am3 ;Combo de Actualización~20~lga1851~ (?:lga|s)?1851 ;Combo de Actualización~21~lga1700~ (?:lga|s)?1700 ;Combo de Actualización~22~*~ (?:lga|s)?(?:1200|1151) ;Combo de Actualización~23~am5~ryzen [0-9]+ [7-9][0-9]{3};Combo de Actualización~24~am4~ryzen [0-9]+ [3-6][0-9]{3};Combo de Actualización~25~lga1851~ultra [0-9]+ 2[0-9]{2};Combo de Actualización~26~lga1700~i[3579] 1[234][0-9]{2};Combo de Actualización~27~lga1700~(?=.* (?:pentium|celeron) )(?=.* g74[0-9]{2}[a-z]* );Combo de Actualización~28~am4~(?=.* athlon )(?=.* (?:3000g|200ge|220ge|240ge|300ge|320ge) );Combo de Actualización~29~am5~ (?:a620|b650|b840|b850|x670|x870)[a-z0-9]{0,2} ;Combo de Actualización~30~am4~ (?:a520|b450|b550|x570)[a-z0-9]{0,2} ;Combo de Actualización~31~lga1851~ (?:h810|b860|z890)[a-z0-9]{0,2} ;Combo de Actualización~32~lga1700~ (?:h610|b660|b760|z690|z790)[a-z0-9]{0,2}';
    palabras     CONSTANT text := 'plastica,plastico,plasticas,plasticos,polipropileno,pp,madera,maderas,tapizada,tapizadas,tapizado,tapizados,apilable,apilables,nordica,nordicas,tolix,eucalipto,pino,haya,metal,acero,aluminio,1 cuerpo,1 plaza,1 persona,sillas';
BEGIN
    WITH regla AS (
        SELECT split_part(f.fila, '~', 1) AS categoria, split_part(f.fila, '~', 2)::int AS prioridad,
               split_part(f.fila, '~', 3) AS sub, split_part(f.fila, '~', 4) AS re
          FROM unnest(string_to_array(reglas, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url, p.categoria,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
         WHERE p.categoria IN (SELECT r.categoria FROM regla r)
           AND p.bloqueado_por IS NULL
           AND (p.sub_categoria = '' OR (p.categoria = 'Impresión' AND p.sub_categoria = 'impresora'))
    ), nueva AS (
        SELECT k.url, (SELECT r.sub FROM regla r WHERE r.categoria = k.categoria AND k.t ~ r.re ORDER BY r.prioridad LIMIT 1) AS sub
          FROM tok k
    )
    UPDATE productos p
       SET sub_categoria = n.sub
      FROM nueva n
     WHERE p.url = n.url
       AND n.sub IS NOT NULL
       AND n.sub <> '*'
       AND p.sub_categoria IS DISTINCT FROM n.sub;

    WITH silla AS (
        SELECT p.url, COALESCE(s.rubro_forzado, '') AS forzado,
               ' ' || translate(lower(p.nombre), acentos, sin_acentos) || ' ' AS n
          FROM productos p
          LEFT JOIN sitio s ON s.sitio_key = p.sitio_key
         WHERE p.categoria = 'Silla' AND p.bloqueado_por IS NULL AND p.sub_categoria = ''
    )
    UPDATE productos p
       SET sub_categoria = 'comedor',
           rubro = CASE WHEN si.forzado <> '' THEN p.rubro ELSE 'hogar' END
      FROM silla si
     WHERE p.url = si.url
       AND EXISTS (SELECT 1 FROM unnest(string_to_array(palabras, ',')) w WHERE position(' ' || w || ' ' IN si.n) > 0);
END
$v146$;
