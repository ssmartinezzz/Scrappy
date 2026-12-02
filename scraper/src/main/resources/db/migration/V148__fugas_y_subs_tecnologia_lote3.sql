-- V148__fugas_y_subs_tecnologia_lote3.sql
--
-- Picks depth, batch 3 (tecnologia + oficina). Two steps over the stored rows, with the SAME rules the Java classifier and resolvers
-- apply (AccesorioDeEquipoReglas for the moves, SubsPorNombre / EscritorioReglas and the keyword tier of SubcategoryResolver for the
-- subs), so a later renormalizar writes what this writes.
--
-- 1. Leaks. The noun that leads the name decides (the first rule whose context and noun both match wins, in the order of the literal;
--    the context is what the name talks about). A rule only moves a row stored in its own source category (the first field):
--      Teclado     a musical keyboard or its stand (Yamaha, Casio, "teclado musical", piano or organ + keyboard) -> Otros, where musical
--                  instruments already live
--      Fuente      not a PC power supply: LED, CCTV and 12/24/48 V drivers, Philips Hue -> Iluminación; a PoE injector -> Networking;
--                  a USB / PD charger -> Celular (sub Cargador); a pet fountain -> Accesorio para Mascota; a headphone amplifier -> TV y Audio;
--                  silicone moulds and measuring cups -> Bazar
--      Notebook    peripherals that only name the notebook they plug into, with or without a maker first (Dehuka, Tucano, Macally...):
--                  speakers -> TV y Audio, headsets -> Auricular, hubs and adapters (not wireless) -> Cable, disks -> Almacenamiento,
--                  monitors -> Monitor, mice -> Mouse, keyboards and keyboard + mouse kits -> Teclado, microphones -> Micrófono,
--                  a branded sleeve or backpack -> Mochila, "soporte para portátiles" -> Soporte Laptop, a name that leads with
--                  "Tablet" -> Tablet (the notebook rule had read its "128GB SSD 11 pulgadas")
--    No category is invented. A row locked by hand (bloqueado_por) is never touched. The sub of a moved row is the one the resolver of
--    its new category gives (the follower rules of step 2, or the two special cases below); rubro is what RubroResolver gives it (a
--    site with a forced rubro keeps its rubro; any other takes the sub row, else the category row, of categoria_rubro, else keeps the
--    stored one).
-- 2. Subs. First match of the category in prioridad order; a rule is over the tokens of the name ('t', same as the Java SubsPorNombre)
--    or over the name with its punctuation kept ('n', the keyword tier). Only a blank sub is filled, except that a Teclado combo and a
--    Mouse ergonómico overwrite the sub they outrank (inalámbrico, gamer, mecánico). Categories of the first group are filled whole;
--    those of the second only on the rows step 1 just brought in:
--      Teclado   Combo teclado + mouse > mecánico > inalámbrico > gamer
--      Mouse     ergonómico (vertical, trackball, Logitech Lift / MX Ergo; "ergonómico" without gamer, gaming, Razer or RGB) > inalámbrico > gamer
--      Cooler    líquida (the old words plus watercooler, líquido, coreliquid, masterliquid; never paste or pads) > gabinete > pasta >
--                Cooler de aire (a CPU, a socket, a tower, a model line) > Ventilador (a fan, a 80-200 mm token)
--      Mini PC   Barebone (sold without memory or disk) > AMD Ryzen > Intel
--      Escritorio  Motorizado (V142) > Gamer
--      followers Micrófono and Tablet (the V147 rules), Almacenamiento, Monitor and Cable (their keyword subs)
-- Both rule literals are ';'-joined, one rule per piece; the regexes are the same text as the Java over the same tokens (the name
-- lower-cased, accent-folded, every run of non [a-z0-9] one space, space-padded). Re-runnable: a second run finds nothing to move and no
-- blank sub it can fill. The V40 trigger bumps catalog_version once at COMMIT. No ALTER TABLE on productos, so the SET CONSTRAINTS
-- flush of V112 is not needed. One block, so the names and the accent lists are written once (Sonar S1192).
DO $v148$
DECLARE
    acentos      CONSTANT text := 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ';
    sin_acentos  CONSTANT text := 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN';
    propias      CONSTANT text[] := ARRAY['Teclado', 'Mouse', 'Cooler', 'Mini PC', 'Escritorio'];
    sobreescribe CONSTANT text[] := ARRAY['Combo teclado + mouse', 'ergonómico'];
    movimientos  CONSTANT text := '1~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~TV y Audio~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:altavoces|parlantes?|bocinas?) ;2~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Auricular~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:auriculares?|headsets?) ;3~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Cable~^(?!.* (?:wifi|bluetooth|wireless) ) (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:hubs?|adaptador(?:es)?|convertidor(?:es)?|docks?|docking) ;4~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Almacenamiento~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:discos?|ssd|hdd) ;5~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Monitor~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?monitor(?:es)? ;6~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Mouse~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:mouses?|ratones|raton) ;7~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Teclado~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?(?:teclados?|(?:combo|kit) (?:de )?(?:teclado|mouse)) ;8~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Micrófono~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) )?microfonos? ;9~Notebook~(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)~Mochila~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) (?:fundas?|mochilas?|bolsos?|maletin(?:es)?|sleeves?) ;10~Notebook~ portatiles ~Soporte Laptop~^ (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:soportes?|bases?) ;11~Notebook~ (?:tablets?|tabletas?|ipad|galaxy tab) ~Tablet~^(?!.* (?:didactica|pizarra magica|de juguete) ) (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*tablets? ;12~Teclado~ (?:organos?|pianos?|sintetizador(?:es)?|yamaha|casio) ~Otros~^(?=.* (?:teclados?|keyboards?|pianos? electronico) )(?=.* (?:yamaha|casio|musical|musicales|sintetizador|pianos?|organos?) )(?!.* (?:gamer|gaming|mouse|mecanico|pc|rgb|inalambrico|keycaps|infantil|bebe|didactico|didactica|animalitos|koala) );13~Fuente~ fuentes? ~Iluminación~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*(?:philips )?hue ;14~Fuente~ fuentes? ~Networking~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*fuentes? (?=.* (?:poe|ubiquiti) );15~Fuente~ fuentes? ~Iluminación~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*fuentes? (?:de alimentacion )?(?=.* (?:switching|led|12v|24v|48v|dimerizable|dali|riel|regulada|cctv|1ah|800ma) )(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete|usb|pd) );16~Fuente~ fuentes? ~Celular~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*fuentes? (?:de alimentacion )?(?=.* (?:cargador|puertos? usb|pd port) )(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete) );17~Fuente~ fuentes? ~Accesorio para Mascota~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*bebederos? ;18~Fuente~ fuentes? ~TV y Audio~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*amplificador(?:es)? ;19~Fuente~ (?:moldes?|tazas? medidoras?) ~Bazar~^ (?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*(?:moldes? (?:budineras?|tortera|de silicona)|tazas? medidoras?) ';
    reglas       CONSTANT text := 'Teclado~1~Combo teclado + mouse~^(?! (?:(?:pack|kit|combo|set|reacondicionado|recarga|x|[0-9]+) )*(?:pad|alfombrilla|soportes?|fundas?|limpiador|cepillo) )(?=.* (?:teclados?|keyboards?) )(?=.* (?:mouses?|ratones|raton) );Mouse~5~ergonómico~ (?:vertical|trackball|ergoball|ergo lift|mx ergo|ergo m575s?) ;Mouse~6~ergonómico~^(?!.* (?:gamer|gaming|razer|rgb) )(?=.* (?:ergonomic[oa]s?|ergonomic) );Cooler~9~líquida~^(?!.* (?:pasta|grasa|pad|pads|thermal|termica|metal) )(?=.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) );Cooler~10~gabinete~ (?:gabinete|case) ;Cooler~11~pasta~ (?:grasa|pasta) ;Cooler~12~Cooler de aire~^(?!.* (?:pasta|grasa|pad|pads|thermal|termica|bracket|soporte|alfombra|mouse|teclado|riser|combo|cables) )(?=.* (?:cpu|procesador(?:es)?|amd|intel|am[345]|lga ?[0-9]+|1700|1200|1151|1851|115x|disipador(?:es)?|torre|aire|air|heatpipes?|tdp|hyper|frozn|corefrozr|astria|gamma|ak[0-9]+|ux[0-9]+|se 214) );Cooler~13~Ventilador~^(?!.* (?:pasta|grasa|pad|pads|thermal|termica|bracket|soporte|alfombra|mouse|teclado|riser|combo|cables) )(?=.* (?:fans?|ventiladores?|cryofan|(?:80|92|120|140|200) ?mm) );Mini PC~14~Barebone~ (?:barebones?|s ram|s memo|s memoria|sin memoria|sin ram|sin disco|s disco) ;Mini PC~15~AMD Ryzen~ (?:amd|ryzen[a-z]*|r[3579]|athlon) ;Mini PC~16~Intel~ (?:intel|core|celeron|pentium|i[3579]|ultra [3579]|cubi|brix) ;Escritorio~17~Motorizado~^(?=.* (?:motor|motores|motorizad[oa]s?|electric[oa]s?) )(?!.* (?:sin motor|manual(?:es)?) );Escritorio~18~Gamer~ (?:gamer|gaming|rgb|argb|glow station|gd 160) ;Micrófono~19~Corbatero~ (?:corbater(?:o|a|os|as)?|lavalier|lapel|solapa) ;Micrófono~20~Inalámbrico~ (?:inalambric[oa]s?|inalmabrico|wireless|uhf|vhf|bluetooth|dji mic|mic mini|hollyland lark|tx) ;Micrófono~21~USB~ (?:usb|type c|tipo c|yeti|snowball|quadcast|solocast|seiren|wave 3|wave neo|carnyx) ;Micrófono~22~Condensador~ (?:condensador(?:es)?|condenser|at2020|at2035|bm ?800) ;Micrófono~23~Dinámico~ (?:dinamic[oa]s?|sm ?57|sm ?58|sm7db?|wave dx) ;Tablet~24~Kids~ (?:kids?|ninos?|infantil(?:es)?|nenes|chicos) ;Tablet~25~iPad~ ipad ;Tablet~26~Samsung~ (?:samsung|galaxy tab) ;Tablet~27~Lenovo~ lenovo ';
    reglas_n     CONSTANT text := 'Teclado~2~mecánico~ (?:mecanico|mechanical) ;Teclado~3~inalámbrico~ (?:inalambrico|wireless|bluetooth) ;Teclado~4~gamer~ (?:gamer|gaming) ;Mouse~7~inalámbrico~ (?:inalambrico|wireless|bluetooth) ;Mouse~8~gamer~ (?:gamer|gaming) ;Almacenamiento~28~nvme~ (?:nvme|m\.2) ;Almacenamiento~29~ssd~ ssd ;Almacenamiento~30~hdd~ (?:hdd|rigido|duro) ;Almacenamiento~31~pendrive~ pendrive ;Almacenamiento~32~microsd~ (?:microsd|micro sd|sd) ;Monitor~33~curvo~ (?:curvo|curved) ;Monitor~34~gaming~ (?:gaming|gamer|144hz|165hz|240hz) ;Monitor~35~4k~ (?:4k|uhd|qhd) ;Cable~36~video~ (?:hdmi|displayport|display port|vga|dvi) ;Cable~37~usb~ usb ;Cable~38~poder~ (?:power|alimentacion|poder) ';
    movidas      text[];
BEGIN
    WITH mv AS (
        SELECT split_part(f.fila, '~', 1)::int AS prioridad, split_part(f.fila, '~', 2) AS desde, split_part(f.fila, '~', 3) AS contexto,
               split_part(f.fila, '~', 4) AS destino, split_part(f.fila, '~', 5) AS re
          FROM unnest(string_to_array(movimientos, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url, p.categoria AS de, COALESCE(s.rubro_forzado, '') AS forzado,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t
          FROM productos p
          LEFT JOIN sitio s ON s.sitio_key = p.sitio_key
         WHERE p.categoria IN (SELECT m.desde FROM mv m) AND p.bloqueado_por IS NULL
    ), a AS (
        SELECT k.*, (SELECT m.destino FROM mv m WHERE m.desde = k.de AND k.t ~ m.contexto AND k.t ~ m.re ORDER BY m.prioridad LIMIT 1) AS a
          FROM tok k
    ), b AS (
        SELECT a.*,
               CASE a.a
                   WHEN 'Mochila' THEN CASE WHEN a.t ~ ' (?:trekking|hiking|outdoor) ' THEN 'trekking'
                                            WHEN a.t ~ ' (?:deportiva|gym|sport) ' THEN 'deportiva'
                                            WHEN a.t ~ ' (?:notebook|laptop|portanotebook) ' THEN 'notebook' ELSE '' END
                   WHEN 'TV y Audio' THEN CASE WHEN a.t ~ ' (?:parlantes?|altavoces|bocinas?) ' THEN 'Parlante' ELSE '' END
                   WHEN 'Celular' THEN 'Cargador'
                   ELSE '' END AS sub
          FROM a
         WHERE a.a IS NOT NULL AND a.a <> a.de
    ), upd AS (
        UPDATE productos p
           SET categoria = b.a,
               sub_categoria = b.sub,
               rubro = CASE WHEN b.forzado <> '' THEN p.rubro
                            ELSE COALESCE((SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = b.a AND cr.sub_categoria = b.sub),
                                          (SELECT cr.rubro FROM categoria_rubro cr WHERE cr.categoria = b.a AND cr.sub_categoria = ''),
                                          p.rubro) END
          FROM b
         WHERE p.url = b.url
        RETURNING p.url
    )
    SELECT array_agg(u.url) INTO movidas FROM upd u;

    WITH regla AS (
        SELECT split_part(f.fila, '~', 1) AS categoria, split_part(f.fila, '~', 2)::int AS prioridad,
               split_part(f.fila, '~', 3) AS sub, split_part(f.fila, '~', 4) AS re, true AS por_tokens
          FROM unnest(string_to_array(reglas, ';')) AS f(fila)
        UNION ALL
        SELECT split_part(f.fila, '~', 1), split_part(f.fila, '~', 2)::int, split_part(f.fila, '~', 3), split_part(f.fila, '~', 4), false
          FROM unnest(string_to_array(reglas_n, ';')) AS f(fila)
    ), tok AS (
        SELECT p.url, p.categoria, p.sub_categoria AS actual,
               ' ' || btrim(regexp_replace(' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t,
               ' ' || lower(translate(p.nombre, acentos, sin_acentos)) || ' ' AS n
          FROM productos p
         WHERE p.bloqueado_por IS NULL
           AND p.categoria IN (SELECT r.categoria FROM regla r)
           AND (p.categoria = ANY(propias) OR p.url = ANY(movidas))
    ), nueva AS (
        SELECT k.url, k.actual,
               (SELECT r.sub FROM regla r
                 WHERE r.categoria = k.categoria AND CASE WHEN r.por_tokens THEN k.t ~ r.re ELSE k.n ~ r.re END
                 ORDER BY r.prioridad LIMIT 1) AS sub
          FROM tok k
    )
    UPDATE productos p
       SET sub_categoria = n.sub
      FROM nueva n
     WHERE p.url = n.url
       AND n.sub IS NOT NULL
       AND p.sub_categoria IS DISTINCT FROM n.sub
       AND (p.sub_categoria = '' OR n.sub = ANY(sobreescribe));
END
$v148$;
