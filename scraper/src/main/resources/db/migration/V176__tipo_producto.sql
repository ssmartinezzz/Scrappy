-- V176__tipo_producto.sql
--
-- Gives every offer of a supported family ONE persisted identity for "the same sellable item, whatever store sells it": tipo_producto. Until now
-- the grouping (/api/grupos) matched names with tolerant similarity at read time, so two stores selling the same Kingston NV3 1 TB could fall
-- in different groups, and a group could not be named, counted or joined in SQL. The Java resolvers (ar.scraper.tipoproducto) own the key: the
-- name is split into tokens, the attributes the family declares as required (brand, model, capacity, ...) are resolved to an exact string, and
-- two offers are the same item exactly when they share the row. A name that lacks a required part gets no entity (productos.tipo_producto_id
-- stays NULL): not joining is always safer than joining two different items.
--
-- tipo_producto holds one row per (categoria, clave). clave is the exact key; marca, modelo and etiqueta are the descriptive columns the
-- resolver derived from it. Blank is NULL, never a sentinel; categoria is a foreign key to the closed vocabulary so a typo cannot create an
-- entity in a category that does not exist. productos.tipo_producto_id is NULL until a row is assigned (the Java reposition backfills the
-- existing rows, sp_upsert_run assigns the scraped ones in the same transaction as the product row).
--
-- tipo_producto_asegurar is the get-or-create: it returns the id of (categoria, clave), creating the row if missing, and is safe under
-- concurrent upserts (ON CONFLICT DO NOTHING and a second lookup). An unknown categoria returns NULL instead of aborting the whole batch.
--
-- The trigger sets tipo_producto_id back to NULL when categoria changes without the id changing (renormalizar, reclasificar and ML refinement
-- write categoria without knowing about entities), so a row never keeps an entity of a category it no longer has; the Java reposition then
-- recomputes it. The trigger leaves nombre alone: the only writer of nombre is sp_upsert_run, which recomputes the id with it.
CREATE TABLE tipo_producto (
    id        INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    categoria TEXT NOT NULL REFERENCES categoria (nombre),
    marca     TEXT CHECK (marca IS NULL OR length(btrim(marca)) > 0),
    modelo    TEXT CHECK (modelo IS NULL OR length(btrim(modelo)) > 0),
    clave     TEXT NOT NULL CHECK (length(btrim(clave)) > 0),
    etiqueta  TEXT NOT NULL CHECK (length(btrim(etiqueta)) > 0),
    CONSTRAINT uq_tipo_producto_clave UNIQUE (categoria, clave)
);

ALTER TABLE productos ADD COLUMN tipo_producto_id INTEGER REFERENCES tipo_producto (id);

CREATE INDEX idx_productos_tipo_producto ON productos (tipo_producto_id) WHERE tipo_producto_id IS NOT NULL;

CREATE FUNCTION tipo_producto_asegurar(p_categoria TEXT, p_marca TEXT, p_modelo TEXT, p_clave TEXT, p_etiqueta TEXT)
RETURNS INTEGER AS $$
DECLARE
    v_id INTEGER;
BEGIN
    IF nullif(btrim(p_clave), '') IS NULL OR nullif(btrim(p_etiqueta), '') IS NULL THEN
        RETURN NULL;
    END IF;
    SELECT t.id INTO v_id FROM tipo_producto t WHERE t.categoria = p_categoria AND t.clave = p_clave;
    IF v_id IS NOT NULL THEN
        RETURN v_id;
    END IF;
    PERFORM 1 FROM categoria WHERE nombre = p_categoria;
    IF NOT FOUND THEN
        RETURN NULL;
    END IF;
    INSERT INTO tipo_producto (categoria, marca, modelo, clave, etiqueta)
    VALUES (p_categoria, nullif(btrim(p_marca), ''), nullif(btrim(p_modelo), ''), p_clave, p_etiqueta)
    ON CONFLICT (categoria, clave) DO NOTHING
    RETURNING id INTO v_id;
    IF v_id IS NULL THEN
        SELECT t.id INTO v_id FROM tipo_producto t WHERE t.categoria = p_categoria AND t.clave = p_clave;
    END IF;
    RETURN v_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION productos_tipo_producto_invalidar() RETURNS trigger AS $$
BEGIN
    NEW.tipo_producto_id := NULL;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_productos_tipo_producto
    BEFORE UPDATE OF categoria ON productos
    FOR EACH ROW
    WHEN (OLD.tipo_producto_id IS NOT NULL
          AND NEW.tipo_producto_id IS NOT DISTINCT FROM OLD.tipo_producto_id
          AND NEW.categoria IS DISTINCT FROM OLD.categoria)
    EXECUTE FUNCTION productos_tipo_producto_invalidar();
