-- V171__segmento.sql
--
-- Gives every product ONE persisted, normalized label: its segmento, the /picks leaf categoria > sub > capacidad. Until now /picks sliced the
-- catalog in Java on every request (sub by exact match, capacity by bucket over producto_attr_*) and the ML pipeline built its own key in
-- Python, so the three views of "the same products" disagreed. SegmentoResolver (Java) owns the leaf; this migration is the schema it writes to.
--
-- segmento is a tree. A categoria node (sub NULL, capacidad NULL) is the root, a sub node hangs from it, and a capacity node hangs from the sub
-- node, or from the categoria node when the product has no sub. padre_id is NULL exactly on the roots. sub follows the vocabulary of
-- productos.sub_categoria (same FK, same ON UPDATE CASCADE); capacidad is a slug of segmento_cubeta, the one place on the SQL side that holds
-- the bucket ranges of pcs/capacidad/* (RAM, GPU, Almacenamiento, Fuente, Cooler; max_valor NULL is "no upper bound"). Blank is NULL, never a
-- sentinel. slug is lowercase, accent-free and /-separated ('almacenamiento/nvme/1tb'); etiqueta is the human path ('Almacenamiento · NVMe · 1 TB').
--
-- productos.segmento_id is NULL until a row is assigned (V172 backfills the existing ones, sp_upsert_run assigns the scraped ones). The trigger
-- re-derives it when categoria or sub_categoria change without segmento_id changing, so renormalizar, reclasificar and ML refinement stay
-- consistent without each one knowing about it. A capacity that is not in segmento_cubeta is dropped with a WARNING, and so is a slug collision
-- between two different leaves: the product keeps the parent node (or no segment) instead of aborting the whole upsert batch.
CREATE TABLE segmento_cubeta (
    categoria TEXT     NOT NULL REFERENCES categoria (nombre),
    slug      TEXT     NOT NULL CHECK (length(btrim(slug)) > 0),
    etiqueta  TEXT     NOT NULL CHECK (length(btrim(etiqueta)) > 0),
    orden     SMALLINT NOT NULL,
    min_valor INTEGER  NOT NULL CHECK (min_valor > 0),
    max_valor INTEGER,
    PRIMARY KEY (categoria, slug),
    UNIQUE (categoria, orden),
    CHECK (max_valor IS NULL OR max_valor >= min_valor)
);

INSERT INTO segmento_cubeta (categoria, slug, etiqueta, orden, min_valor, max_valor)
SELECT v.categoria, v.slug, v.etiqueta, v.orden, v.min_valor, v.max_valor
FROM (VALUES
    ('Almacenamiento', '128gb',  '128 GB o menos', 1,    1,    128),
    ('Almacenamiento', '250gb',  '250 GB',         2,  200,    300),
    ('Almacenamiento', '500gb',  '500 GB',         3,  400,    600),
    ('Almacenamiento', '1tb',    '1 TB',           4,  900,   1100),
    ('Almacenamiento', '2tb',    '2 TB',           5, 1800,   2200),
    ('Almacenamiento', '4tb',    '4 TB',           6, 3600,   4400),
    ('Almacenamiento', '6tb',    '5 o 6 TB',       7, 5000,   6500),
    ('Almacenamiento', '8tb',    '8 TB o más',     8, 7000, NULL),
    ('RAM',            '4gb',    '4 GB o menos',   1,    1,      4),
    ('RAM',            '8gb',    '8 GB',           2,    6,     11),
    ('RAM',            '16gb',   '16 GB',          3,   12,     23),
    ('RAM',            '32gb',   '32 GB',          4,   24,     47),
    ('RAM',            '64gb',   '64 GB o más',    5,   48, NULL),
    ('GPU',            '2gb',    '2 GB o menos',   1,    1,      2),
    ('GPU',            '4gb',    '4 GB',           2,    3,      4),
    ('GPU',            '6gb',    '6 GB',           3,    5,      6),
    ('GPU',            '8gb',    '8 GB',           4,    7,      8),
    ('GPU',            '10gb',   '10 GB',          5,    9,     10),
    ('GPU',            '12gb',   '12 GB',          6,   11,     12),
    ('GPU',            '16gb',   '16 GB',          7,   13,     16),
    ('GPU',            '20gb',   '20 GB',          8,   17,     20),
    ('GPU',            '24gb',   '24 GB o más',    9,   21, NULL),
    ('Fuente',         '500w',   'Hasta 500 W',    1,    1,    540),
    ('Fuente',         '650w',   '550–650 W',      2,  541,    675),
    ('Fuente',         '850w',   '700–850 W',      3,  676,    950),
    ('Fuente',         '1000w',  '1000 W o más',   4,  951, NULL),
    ('Cooler',         '120mm',  '120 / 140 mm',   1,    1,    200),
    ('Cooler',         '240mm',  '240 mm',         2,  201,    260),
    ('Cooler',         '280mm',  '280 mm',         3,  261,    320),
    ('Cooler',         '360mm',  '360 mm o más',   4,  321, NULL)
) AS v (categoria, slug, etiqueta, orden, min_valor, max_valor);

CREATE TABLE segmento (
    id        INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    categoria TEXT    NOT NULL REFERENCES categoria (nombre),
    sub       TEXT    REFERENCES sub_categoria (nombre) ON UPDATE CASCADE,
    capacidad TEXT,
    padre_id  INTEGER REFERENCES segmento (id),
    slug      TEXT    NOT NULL UNIQUE,
    etiqueta  TEXT    NOT NULL CHECK (length(btrim(etiqueta)) > 0),
    CONSTRAINT uq_segmento_hoja UNIQUE NULLS NOT DISTINCT (categoria, sub, capacidad),
    CONSTRAINT fk_segmento_cubeta FOREIGN KEY (categoria, capacidad) REFERENCES segmento_cubeta (categoria, slug),
    CONSTRAINT ck_segmento_padre CHECK ((sub IS NULL AND capacidad IS NULL) = (padre_id IS NULL))
);

CREATE INDEX idx_segmento_padre ON segmento (padre_id) WHERE padre_id IS NOT NULL;

ALTER TABLE productos ADD COLUMN segmento_id INTEGER REFERENCES segmento (id);

CREATE INDEX idx_productos_segmento ON productos (segmento_id) WHERE segmento_id IS NOT NULL;

CREATE FUNCTION segmento_slug(p_texto TEXT) RETURNS TEXT AS $$
    SELECT trim(both '-' FROM regexp_replace(lower(translate(p_texto,
        'ÁÀÂÄÃÅÉÈÊËÍÌÎÏÓÒÔÖÕÚÙÛÜÑÇáàâäãåéèêëíìîïóòôöõúùûüñç',
        'AAAAAAEEEEIIIIOOOOOUUUUNCaaaaaaeeeeiiiiooooouuuunc')), '[^a-z0-9]+', '-', 'g'))
$$ LANGUAGE sql IMMUTABLE;

CREATE FUNCTION segmento_capacidad_de(p_url TEXT, p_categoria TEXT) RETURNS TEXT AS $$
    SELECT c.slug
    FROM (SELECT CASE p_categoria
                     WHEN 'RAM'            THEN (SELECT capacidad_gb FROM producto_attr_ram WHERE url = p_url)
                     WHEN 'GPU'            THEN (SELECT capacidad_gb FROM producto_attr_gpu WHERE url = p_url)
                     WHEN 'Almacenamiento' THEN (SELECT capacidad_gb FROM producto_attr_almacenamiento WHERE url = p_url)
                     WHEN 'Fuente'         THEN (SELECT watts FROM producto_attr_fuente WHERE url = p_url)
                     WHEN 'Cooler'         THEN (SELECT radiador_mm FROM producto_attr_cooler WHERE url = p_url)
                 END AS valor) v
    JOIN segmento_cubeta c ON c.categoria = p_categoria
                          AND v.valor BETWEEN c.min_valor AND COALESCE(c.max_valor, 2147483647)
    ORDER BY c.orden
    LIMIT 1
$$ LANGUAGE sql STABLE;

CREATE FUNCTION segmento_nodo(p_categoria TEXT, p_sub TEXT, p_capacidad TEXT, p_padre INTEGER,
                              p_slug TEXT, p_etiqueta TEXT) RETURNS INTEGER AS $$
DECLARE
    v_id INTEGER;
BEGIN
    SELECT id INTO v_id FROM segmento
    WHERE slug = p_slug AND categoria = p_categoria
      AND sub IS NOT DISTINCT FROM p_sub AND capacidad IS NOT DISTINCT FROM p_capacidad;
    IF v_id IS NULL THEN
        INSERT INTO segmento (categoria, sub, capacidad, padre_id, slug, etiqueta)
        VALUES (p_categoria, p_sub, p_capacidad, p_padre, p_slug, p_etiqueta)
        ON CONFLICT DO NOTHING
        RETURNING id INTO v_id;
        IF v_id IS NULL THEN
            SELECT id INTO v_id FROM segmento
            WHERE slug = p_slug AND categoria = p_categoria
              AND sub IS NOT DISTINCT FROM p_sub AND capacidad IS NOT DISTINCT FROM p_capacidad;
        END IF;
    END IF;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION segmento_asegurar(p_categoria TEXT, p_sub TEXT, p_capacidad TEXT) RETURNS INTEGER AS $$
DECLARE
    v_categoria TEXT := nullif(btrim(p_categoria), '');
    v_sub       TEXT := nullif(btrim(p_sub), '');
    v_capacidad TEXT := nullif(btrim(p_capacidad), '');
    v_slug_cat  TEXT;
    v_slug_sub  TEXT;
    v_slug      TEXT;
    v_id        INTEGER;
    v_nodo      INTEGER;
    v_etiqueta  TEXT;
    v_cubeta    TEXT;
BEGIN
    IF v_categoria IS NULL THEN
        RETURN NULL;
    END IF;
    IF v_capacidad IS NOT NULL THEN
        SELECT etiqueta INTO v_cubeta FROM segmento_cubeta WHERE categoria = v_categoria AND slug = v_capacidad;
        IF v_cubeta IS NULL THEN
            RAISE WARNING 'segmento_asegurar: capacity % is not a bucket of % and was dropped', v_capacidad, v_categoria;
            v_capacidad := NULL;
        END IF;
    END IF;
    v_slug_cat := segmento_slug(v_categoria);
    v_slug_sub := CASE WHEN v_sub IS NOT NULL THEN v_slug_cat || '/' || segmento_slug(v_sub) END;
    v_slug := coalesce(v_slug_sub, v_slug_cat) || CASE WHEN v_capacidad IS NOT NULL THEN '/' || v_capacidad ELSE '' END;

    SELECT id INTO v_id FROM segmento
    WHERE slug = v_slug AND categoria = v_categoria
      AND sub IS NOT DISTINCT FROM v_sub AND capacidad IS NOT DISTINCT FROM v_capacidad;
    IF v_id IS NOT NULL THEN
        RETURN v_id;
    END IF;

    v_id := segmento_nodo(v_categoria, NULL, NULL, NULL, v_slug_cat, v_categoria);
    IF v_id IS NULL THEN
        RAISE WARNING 'segmento_asegurar: slug % collides with another leaf, the product keeps no segment', v_slug_cat;
        RETURN NULL;
    END IF;
    IF v_sub IS NOT NULL THEN
        SELECT coalesce(c.etiqueta, v_sub) INTO v_etiqueta
        FROM (SELECT 1) AS fila
        LEFT JOIN sub_categoria_chip c ON c.categoria = v_categoria AND c.sub_categoria = v_sub;
        v_nodo := segmento_nodo(v_categoria, v_sub, NULL, v_id, v_slug_sub, v_categoria || ' · ' || v_etiqueta);
        IF v_nodo IS NULL THEN
            RAISE WARNING 'segmento_asegurar: slug % collides with another leaf, the product keeps its parent node', v_slug_sub;
            RETURN v_id;
        END IF;
        v_id := v_nodo;
    END IF;
    IF v_capacidad IS NOT NULL THEN
        SELECT etiqueta || ' · ' || v_cubeta INTO v_etiqueta FROM segmento WHERE id = v_id;
        v_nodo := segmento_nodo(v_categoria, v_sub, v_capacidad, v_id, v_slug, v_etiqueta);
        IF v_nodo IS NULL THEN
            RAISE WARNING 'segmento_asegurar: slug % collides with another leaf, the product keeps its parent node', v_slug;
            RETURN v_id;
        END IF;
        v_id := v_nodo;
    END IF;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION productos_segmento_sincronizar() RETURNS trigger AS $$
BEGIN
    NEW.segmento_id := segmento_asegurar(NEW.categoria, NEW.sub_categoria, segmento_capacidad_de(NEW.url, NEW.categoria));
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_productos_segmento
    BEFORE UPDATE OF categoria, sub_categoria ON productos
    FOR EACH ROW
    WHEN (NEW.segmento_id IS NOT DISTINCT FROM OLD.segmento_id
          AND (NEW.categoria IS DISTINCT FROM OLD.categoria OR NEW.sub_categoria IS DISTINCT FROM OLD.sub_categoria))
    EXECUTE FUNCTION productos_segmento_sincronizar();
