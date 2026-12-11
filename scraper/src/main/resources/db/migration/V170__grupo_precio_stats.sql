-- V170__grupo_precio_stats.sql
--
-- The ML pipeline scores a product against the price group it belongs to (category, or category + sub + gender, or the parent
-- category when the category is too small), but only the per-category stats were ever persisted, so the detail panel compared the same
-- product against a different population than its percentile used. This migration persists the group the pipeline actually used.
--
-- grupo_precio_stats holds one row per group key (ml_pipeline.py clave_de_precio, e.g. 'remera|compresion|Hombre'), the same twelve
-- stats columns as categoria_stats and a human label of the population. The key is the pipeline's normalized key, not a categoria
-- name, so there is no foreign key. productos.ml_grupo is the key the product was scored with; NULL means the product has not been
-- scored since this migration (readers fall back to the per-category stats).
CREATE TABLE grupo_precio_stats (
    grupo      TEXT             PRIMARY KEY,
    etiqueta   TEXT             NOT NULL,
    n          INTEGER          NOT NULL DEFAULT 0,
    mean       BIGINT           NOT NULL DEFAULT 0,
    median     BIGINT           NOT NULL DEFAULT 0,
    mode       BIGINT           NOT NULL DEFAULT 0,
    std        BIGINT           NOT NULL DEFAULT 0,
    cv         DOUBLE PRECISION NOT NULL DEFAULT 0,
    q1         BIGINT           NOT NULL DEFAULT 0,
    q3         BIGINT           NOT NULL DEFAULT 0,
    iqr        BIGINT           NOT NULL DEFAULT 0,
    mad        BIGINT           NOT NULL DEFAULT 0,
    fence_low  BIGINT           NOT NULL DEFAULT 0,
    fence_high BIGINT           NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ      NOT NULL DEFAULT now()
);

ALTER TABLE productos ADD COLUMN ml_grupo TEXT;
