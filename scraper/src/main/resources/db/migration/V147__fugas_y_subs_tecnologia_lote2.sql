-- V147__fugas_y_subs_tecnologia_lote2.sql
--
-- Picks depth, batch 2 (tecnologia). Two steps over the stored rows, with the SAME rules the Java classifier and resolvers apply
-- (AccesorioDeEquipoReglas for the moves, SubsPorNombre for the subs), so a later renormalizar writes what this writes.
--
-- 1. Leaks. Tablet, Notebook and Micrófono held what is sold for the device, or only mentions it. The noun that leads the name decides
--    (the first rule whose context and noun both match wins, in the order of the literal; the context is the device the name
--    talks about):
--      Tablet      what is sold for a tablet (funda, protector, lápiz, soporte, base, cargador, cable, adaptador, accesorio), e-readers (any
--                  category: Kindle, Kobo, Boox) and drawing tablets -> Otros (a tablet accessory is not a phone accessory, CelularClassifierTest);
--                  "Joystick ..." -> Joystick; "Teclado ..." and a case that names its keyboard -> Teclado (as the iPad ones already are)
--      Notebook    stationery notebooks -> Librería; a stand, base or cooling pad -> Soporte Laptop (a "soporte ... celular" -> Celular, a
--                  "mesa" -> Mesa, as the earlier families already say); funda, bolso, morral, maletín -> Mochila (sub notebook); cargador,
--                  fuente, caddy, cepillo -> Otros
--      Micrófono   a webcam that names its microphone -> Webcam; bocina / parlante -> TV y Audio (sub Parlante); soporte, brazo, pie, clamp, filtro,
--                  receptor, accesorio -> Otros
--    No category is invented: Otros is where the classifier already put what it cannot place. A row locked by hand (bloqueado_por) is
--    never touched. The sub of a moved row is the sub the resolver of its new category would give; rubro is what RubroResolver gives it (a site
--    with a forced rubro keeps its rubro; any other takes the sub row, else the category row, of categoria_rubro, else keeps the stored one).
-- 2. Subs, only where the sub is blank (a row with any other sub, or locked by hand, is never touched), the first rule of the category in
--    prioridad order wins:
--      Micrófono         Corbatero > Inalámbrico > USB > Condensador > Dinámico (a wireless lavalier is a Corbatero; a USB condenser is a USB)
--      UPS               UPS (the word, or a model that is one) > Estabilizador; a protector or a power strip stays empty
--      Tablet            Kids > iPad > Samsung > Lenovo; other makers stay empty
--      Notebook          gamer, oficina (the keyword tier's words) > macbook > core ultra > básica (Celeron, Pentium, Athlon, N-series) > ryzen > intel core
--      Accesorio Gaming  the platform of the Consola rules: pc portátil > playstation > xbox > nintendo switch > nintendo > retro
--      Webcam, Librería  the V146 rules again, for the rows step 1 just moved in
-- Both literals are ';'-joined, one rule per piece; the regexes are the same text as the Java over the same tokens (the name lower-cased,
-- accent-folded, every run of non [a-z0-9] one space, space-padded). Re-runnable: a second run finds nothing to move and no blank sub it can
-- fill. The V40 trigger bumps catalog_version once at COMMIT. No ALTER TABLE on productos, so the SET CONSTRAINTS flush of V112 is not
-- needed. One block, so the names and the accent lists are written once (Sonar S1192).
DO $v147$
DECLARE
    acentos      CONSTANT text := 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ';
    sin_acentos  CONSTANT text := 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN';
    desde        CONSTANT text[] := ARRAY['Tablet', 'Notebook', 'Micrófono'];
    venta        CONSTANT text := '^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*';
    movimientos  CONSTANT text := '1~ (?:e reader|ereader|kobo|kindle|boox|e ink) ~Otros~^;2~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Librería~(?:^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:cuadernos?|journal|diarios?|libretas?) | (?:cuaderno|hojas rayadas|lined pages|espiralado|spiral notebook) );3~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Celular~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*soportes? (?=.* celulares? );4~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Mesa~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*mesas? ;5~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Soporte Laptop~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:soportes?|bases?|coolers?|enfriador(?:es)?|elevador(?:es)?|stands?|brazos?|apoya|accesorio para montar) ;6~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Mochila~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:fundas?|bolsos?|morral(?:es)?|maletin(?:es)?|sleeves?|mochilas?|portanotebooks?|porta notebooks?) ;7~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Otros~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:cargador(?:es)?|fuentes?|caddy|cepillo|limpiador) ;8~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Otros~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:accesorios?|cepillo|limpiador|bases?|atril|(?:tablets?|tabletas?) (?:grafica|de dibujo|digitalizadora|de escritura|escritura|dibujo)) ;9~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Joystick~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*joysticks? ;10~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Teclado~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:teclados? |(?:fundas?|estuches?|cases?|covers?) (?=.* teclados? ));11~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Otros~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:fundas?|estuches?|cases?|covers?|forros?|protectors?|protectores|vidrios?|templados?|films?|micas?|lapiz|lapices|stylus|pencil|soportes?|tripode|holder|cargador(?:es)?|cables?|adaptador(?:es)?) ;12~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Tablet~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*tabletas? (?=.* (?:android|pulgadas) );13~ (?:microfonos?|mic) ~Webcam~^(?! (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*microfonos? )(?=.* (?:webcams?|camaras? web|web cams?) );14~ (?:microfonos?|mic) ~TV y Audio~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:bocinas?|parlantes?|altavoces) ;15~ (?:microfonos?|mic) ~Otros~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:soportes?|brazos?|pies?|clamps?|filtros?|accesorios?|receptors?|arana|pipetas?) ';
    reglas       CONSTANT text := 'Webcam~16~4k~ (?:4k|uhd|ultra hd|2160p) ;Webcam~17~2k~ (?:2k|qhd|1440p|2592x1944) ;Webcam~18~full hd~ (?:fhd|full hd|1080p|1080) ;Webcam~19~hd~ (?:hd|720p) ;Webcam~20~full hd~ (?:c920s?|c922|brio (?:100|300|500)|streamcam) ;Webcam~21~hd~ (?:c270|c505) ;Librería~22~Cartuchera~ (?:cartucheras?|canoplas?) ;Librería~23~Carpeta~ (?:carpetas?|biblioratos?) ;Librería~24~Cuaderno~ (?:cuadernos?|cuadernillos?|libretas?|libretitas?|anotador(?:es)?|blocks?|abc) ;Librería~25~Agenda~ (?:agendas?|planners?|planificador(?:es)?) ;Librería~26~Arte~ (?:temperas?|acuarelas?|pinceles|pincel|pinturas?|plastilinas?|masa para modelar|arte|scrapbook) ;Librería~27~Marcador y Lápiz~ (?:marcador(?:es)?|resaltador(?:es)?|lapiz|lapices|ecolapices|lapiceras?|boligrafos?|biromes?|fibras?|fibrones?|microfibras?|crayones?|(?:set|caja|estuche) (?:de )?colores) ;Micrófono~28~Corbatero~ (?:corbater(?:o|a|os|as)?|lavalier|lapel|solapa) ;Micrófono~29~Inalámbrico~ (?:inalambric[oa]s?|inalmabrico|wireless|uhf|vhf|bluetooth|dji mic|mic mini|hollyland lark|tx) ;Micrófono~30~USB~ (?:usb|type c|tipo c|yeti|snowball|quadcast|solocast|seiren|wave 3|wave neo|carnyx) ;Micrófono~31~Condensador~ (?:condensador(?:es)?|condenser|at2020|at2035|bm ?800) ;Micrófono~32~Dinámico~ (?:dinamic[oa]s?|sm ?57|sm ?58|sm7db?|wave dx) ;UPS~33~UPS~^(?! bateria)(?=.* (?:ups|no break|apc (?:back|easy|connect)|(?:trv|lyonn) (?:neo|ctb)) );UPS~34~Estabilizador~^(?! bateria)(?=.* estabilizador(?:es)? );Tablet~35~Kids~ (?:kids?|ninos?|infantil(?:es)?|nenes|chicos) ;Tablet~36~iPad~ ipad ;Tablet~37~Samsung~ (?:samsung|galaxy tab) ;Tablet~38~Lenovo~ lenovo ;Notebook~39~gamer~ (?:gamer|gaming) ;Notebook~40~oficina~ (?:oficina|business) ;Notebook~41~macbook~ macbook ;Notebook~42~core ultra~ (?:core ultra|ultra ?[3579]) ;Notebook~43~básica~ (?:celeron|pentium|athlon|n100|n150|n200|n95|n97|n305|n4020|n4500|n5095|n5100|n6000|j4125) ;Notebook~44~ryzen~ (?:ryzen[a-z]*|r[3579]) ;Notebook~45~intel core~ (?:core i[3579]|core u?[3579]|i[3579]|ci[3579]|[uc][3579] [0-9]{3}[a-z]?) ;Accesorio Gaming~46~pc portátil~ (?:steam deck|rog ally|legion go|msi claw|ayaneo|ayn odin|onexplayer|gpd win) ;Accesorio Gaming~47~playstation~ (?:ps1|ps2|ps3|ps4|ps5|psp|ps vita|psvita|playstation|ps portal|ps vr2?|psvr2?|dualsense|dualshock) ;Accesorio Gaming~48~xbox~ xbox ;Accesorio Gaming~49~nintendo switch~ (?:switch|swithc|nsw|ns2|sw2|joy con|joycon) ;Accesorio Gaming~50~nintendo~ (?:nintendo|3ds|2ds|dsi|nds|wii|game boy|gameboy|gba|gamecube|n64|snes|nes|virtual boy) ;Accesorio Gaming~51~retro~ (?:retro|retro bit|retrobit|sega|atari|famicom|dreamcast|saturn|master system|neo geo) ';
BEGIN
    WITH mv AS (
        SELECT split_part(f.fila, '~', 1)::int AS prioridad, split_part(f.fila, '~', 2) AS contexto,
               split_part(f.fila, '~', 3) AS destino, split_part(f.fila, '~', 4) AS re
          FROM unnest(string_to_array(movimientos, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url, p.categoria AS de, p.rubro, COALESCE(s.rubro_forzado, '') AS forzado,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
          LEFT JOIN sitio s ON s.sitio_key = p.sitio_key
         WHERE p.categoria = ANY(desde) AND p.bloqueado_por IS NULL
    ), a AS (
        SELECT k.*, (SELECT m.destino FROM mv m WHERE k.t ~ m.contexto AND k.t ~ m.re ORDER BY m.prioridad LIMIT 1) AS a,
               split_part(btrim(regexp_replace(k.t, venta, ' ')), ' ', 1) AS cabeza
          FROM tok k
    ), b AS (
        SELECT a.*,
               CASE a.a
                   WHEN 'Celular' THEN 'Soporte'
                   WHEN 'Mochila' THEN CASE WHEN a.t ~ ' (?:trekking|hiking|outdoor) ' THEN 'trekking'
                                            WHEN a.t ~ ' (?:deportiva|gym|sport) ' THEN 'deportiva'
                                            WHEN a.t ~ ' (?:notebook|laptop|portanotebook) ' THEN 'notebook' ELSE '' END
                   WHEN 'Teclado' THEN CASE WHEN a.t ~ ' (?:mecanico|mechanical) ' THEN 'mecánico'
                                            WHEN a.t ~ ' (?:inalambrico|wireless|bluetooth) ' THEN 'inalámbrico'
                                            WHEN a.t ~ ' (?:gamer|gaming) ' THEN 'gamer' ELSE '' END
                   WHEN 'Joystick' THEN 'gamepad'
                   WHEN 'TV y Audio' THEN 'Parlante'
                   ELSE '' END AS sub
          FROM a
         WHERE a.a IS NOT NULL AND a.a <> a.de
    )
    UPDATE productos p
       SET categoria = b.a,
           sub_categoria = b.sub,
           rubro = CASE WHEN b.forzado <> '' THEN p.rubro
                        ELSE COALESCE((SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = b.a AND cr.sub_categoria = b.sub),
                                      (SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = b.a AND cr.sub_categoria = ''),
                                      p.rubro) END
      FROM b
     WHERE p.url = b.url;

    WITH regla AS (
        SELECT split_part(f.fila, '~', 1) AS categoria, split_part(f.fila, '~', 2)::int AS prioridad,
               split_part(f.fila, '~', 3) AS sub, split_part(f.fila, '~', 4) AS re
          FROM unnest(string_to_array(reglas, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url, p.categoria,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
         WHERE p.categoria IN (SELECT r.categoria FROM regla r) AND p.bloqueado_por IS NULL AND p.sub_categoria = ''
    ), nueva AS (
        SELECT k.url, (SELECT r.sub FROM regla r WHERE r.categoria = k.categoria AND k.t ~ r.re ORDER BY r.prioridad LIMIT 1) AS sub
          FROM tok k
    )
    UPDATE productos p
       SET sub_categoria = n.sub
      FROM nueva n
     WHERE p.url = n.url AND n.sub IS NOT NULL;
END
$v147$;
