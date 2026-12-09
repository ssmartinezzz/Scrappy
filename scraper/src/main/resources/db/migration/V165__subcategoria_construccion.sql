-- V165__subcategoria_construccion.sql
--
-- Gives sub_categoria to nine construccion categorias that had none (about 8,500 active rows): Pintura,
-- Impermeabilizante, Accesorio de Caño, Herraje, Herramienta Eléctrica, Revestimiento, Tornillo, Llave de Luz and Fijación. The
-- labels are the words the Argentine hardware store and corralón use (Látex, Esmalte Sintético, Membrana Líquida, Cupla y Unión,
-- Línea Armada, Tirafondo...). The LEADING NOUN decides, as in V128-V131 and V162-V164: ConstruccionSubcategoryResolver (Java) owns the
-- rules; a name no rule claims keeps an empty sub, there is no catch-all.
--
-- This migration seeds VOCABULARY only: the sub_categoria rows (productos.sub_categoria and sp_upsert_run store NULL silently for a
-- sub that is not here, V151) and the chips of each categoria. It does NOT update a product: rows get their sub on the next scrape or
-- POST /ml/renormalizar, which run the same Java code. Rows that belong to ANOTHER categoria (wrenches in Llave de Luz, circuit
-- breakers in Fijación, duct fittings in Fijación, enduido in Revestimiento) get no sub
-- (docs/KNOWN_ISSUES.md). Accesorio de Pintura (59% from names, a third of its rows are paints), Taladro (76% by type, two axes
-- that do not reach the bar) and Accesorio de Herramienta (79%, and its remaining subs mostly label rows of other categorias) are not seeded.
--
-- One single-line literal, rows 'categoria|sub' joined by ';' in chip order (no raw newline: Sonar flags one inside a literal and
-- long VALUES lists as duplication). A sub name that already exists is kept; every insert is ON CONFLICT.
-- sembrar_subcategorias(filas) seeds the subs and their chips from 'categoria|sub[|etiqueta]' rows joined by ';'.
-- Defined here and reused by every later taxonomy migration; dropped by the V165 rollback block.
CREATE OR REPLACE FUNCTION sembrar_subcategorias(filas text) RETURNS void
LANGUAGE sql AS $sembrar$
    INSERT INTO sub_categoria (nombre)
    SELECT DISTINCT p[2]
      FROM unnest(string_to_array(filas, ';')) AS t(fila), string_to_array(t.fila, '|') AS p
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
    SELECT p[1], p[2], coalesce(nullif(p[3], ''), p[2]),
           (coalesce((SELECT max(k.orden) FROM sub_categoria_chip k WHERE k.categoria = p[1]), 0)
            + row_number() OVER (PARTITION BY p[1] ORDER BY t.n))::smallint
      FROM unnest(string_to_array(filas, ';')) WITH ORDINALITY AS t(fila, n), string_to_array(t.fila, '|') AS p
    ON CONFLICT (categoria, sub_categoria) DO NOTHING;
$sembrar$;

SELECT sembrar_subcategorias('Pintura|Esmalte Sintético;Pintura|Látex;Pintura|Impregnante y Protector de Madera;Pintura|Aerosol;Pintura|Entonador y Tinta;Pintura|Barniz y Laca;Pintura|Fondo y Sellador;Pintura|Pintura para Pisos y Demarcación;Pintura|Esmalte al Agua;Pintura|Antióxido y Convertidor;Pintura|Pintura para Pileta;Pintura|Acrílico Decorativo;Pintura|Enduido y Masilla;Pintura|Diluyente y Removedor;Impermeabilizante|Membrana Líquida y Acrílico;Impermeabilizante|Impermeabilizante de Frentes y Ladrillo;Impermeabilizante|Hidrófugo y Cementicio;Impermeabilizante|Membrana Asfáltica;Impermeabilizante|Pintura Asfáltica y Emulsión;Impermeabilizante|Venda y Manta;Accesorio de Caño|Codo y Curva;Accesorio de Caño|Cupla y Unión;Accesorio de Caño|Tee y Ramal;Accesorio de Caño|Tapa y Tapón;Accesorio de Caño|Buje y Reducción;Accesorio de Caño|Pileta y Rejilla;Accesorio de Caño|Niple;Accesorio de Caño|Grampa y Soporte;Accesorio de Caño|Rosca, Tuerca y Teflón;Herraje|Tirador y Manija;Herraje|Ménsula y Soporte;Herraje|Pata y Rueda;Herraje|Tapacanto y Perfil;Herraje|Pasador y Cierre;Herraje|Corredera y Riel;Herraje|Número y Letrero;Herramienta Eléctrica|Lijadora y Pulidora;Herramienta Eléctrica|Compresor;Herramienta Eléctrica|Generador y Grupo Electrógeno;Herramienta Eléctrica|Atornillador y Llave de Impacto;Herramienta Eléctrica|Pistola de Pintar;Herramienta Eléctrica|Fresadora y Minitorno;Herramienta Eléctrica|Pistola de Calor;Herramienta Eléctrica|Cepilladora y Garlopa;Herramienta Eléctrica|Engrampadora y Clavadora;Herramienta Eléctrica|Termofusora;Herramienta Eléctrica|Aparejo y Polipasto;Herramienta Eléctrica|Pistola Encoladora y de Silicona;Herramienta Eléctrica|Detector y Medidor;Herramienta Eléctrica|Mezclador y Hormigonera;Herramienta Eléctrica|Martillo y Rotomartillo;Herramienta Eléctrica|Amoladora y Cortadora;Revestimiento|Texturado y Acrílico;Revestimiento|Placa y Panel;Revestimiento|Efecto Piedra y Decorativo;Revestimiento|Base para Revestimiento;Revestimiento|Guarda y Cenefa;Revestimiento|Acústico y Varillado;Tornillo|Tornillo para Madera;Tornillo|Tornillo para Drywall y Steel Framing;Tornillo|Bulón y Perno;Tornillo|Tornillo para Chapa;Tornillo|Tirafondo;Tornillo|Kit de Tornillos y Tarugos;Llave de Luz|Línea Armada;Llave de Luz|Tapa y Placa;Llave de Luz|Tomacorriente;Llave de Luz|Interruptor y Pulsador;Fijación|Tuerca y Arandela;Fijación|Precinto y Abrazadera;Fijación|Pitón y Gancho;Fijación|Soporte, Grampa y Caja;Fijación|Alambre y Cable;Fijación|Remache');
