CREATE TABLE fit (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE CHECK (length(btrim(nombre)) > 0)
);

CREATE TABLE estampado (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE CHECK (length(btrim(nombre)) > 0)
);

CREATE TABLE escote (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE CHECK (length(btrim(nombre)) > 0)
);

CREATE TABLE color (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE CHECK (length(btrim(nombre)) > 0)
);

INSERT INTO fit (nombre) VALUES ('oversize'), ('entallado'), ('regular');
INSERT INTO estampado (nombre) VALUES ('estampado'), ('liso');
INSERT INTO escote (nombre) VALUES ('cuello redondo'), ('en v'), ('capucha'), ('con cuello');
INSERT INTO color (nombre) VALUES
    ('negro'), ('blanco'), ('gris'), ('rojo'), ('rosa'), ('naranja'), ('amarillo'),
    ('verde'), ('azul'), ('celeste'), ('violeta'), ('marron'), ('beige');

INSERT INTO fit (nombre) SELECT DISTINCT btrim(fit) FROM productos WHERE length(btrim(fit)) > 0
ON CONFLICT (nombre) DO NOTHING;
INSERT INTO estampado (nombre) SELECT DISTINCT btrim(estampado) FROM productos WHERE length(btrim(estampado)) > 0
ON CONFLICT (nombre) DO NOTHING;
INSERT INTO escote (nombre) SELECT DISTINCT btrim(escote) FROM productos WHERE length(btrim(escote)) > 0
ON CONFLICT (nombre) DO NOTHING;
INSERT INTO color (nombre) SELECT DISTINCT btrim(color_dominante) FROM productos WHERE length(btrim(color_dominante)) > 0
ON CONFLICT (nombre) DO NOTHING;

CREATE TABLE producto_visual (
    url           text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    fit_id        smallint REFERENCES fit(id),
    estampado_id  smallint REFERENCES estampado(id),
    escote_id     smallint REFERENCES escote(id),
    color_id      smallint REFERENCES color(id),
    CONSTRAINT chk_producto_visual_alguno_conocido CHECK (
        fit_id IS NOT NULL OR estampado_id IS NOT NULL OR escote_id IS NOT NULL OR color_id IS NOT NULL
    )
);

INSERT INTO producto_visual (url, fit_id, estampado_id, escote_id, color_id)
SELECT p.url, f.id, e.id, s.id, c.id
FROM productos p
LEFT JOIN fit f ON f.nombre = btrim(p.fit)
LEFT JOIN estampado e ON e.nombre = btrim(p.estampado)
LEFT JOIN escote s ON s.nombre = btrim(p.escote)
LEFT JOIN color c ON c.nombre = btrim(p.color_dominante)
WHERE f.id IS NOT NULL OR e.id IS NOT NULL OR s.id IS NOT NULL OR c.id IS NOT NULL;

ALTER TABLE productos
    DROP COLUMN fit,
    DROP COLUMN estampado,
    DROP COLUMN escote,
    DROP COLUMN color_dominante;

CREATE CONSTRAINT TRIGGER trg_catalog_version_producto_visual
    AFTER INSERT OR UPDATE OR DELETE ON producto_visual
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION bump_catalog_version();

CREATE TRIGGER trg_catalog_version_producto_visual_truncate
    AFTER TRUNCATE ON producto_visual
    FOR EACH STATEMENT EXECUTE FUNCTION bump_catalog_version();
