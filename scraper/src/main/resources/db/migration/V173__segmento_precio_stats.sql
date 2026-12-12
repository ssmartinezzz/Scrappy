-- V173__segmento_precio_stats.sql
--
-- The ML pipeline now scores a product's price against its persisted segmento (V171), falling back up the segment tree (padre_id) while a node
-- has fewer than MIN_GROUP priced products. This migration persists the stats it used, one row per segment node, and records on each product the
-- node it was scored against.
--
-- segmento_precio_stats mirrors grupo_precio_stats (V170): the same twelve stats columns, but keyed by the segment node instead of by a
-- Python-built text key, so it is a real foreign key and carries no label (the label is segmento.etiqueta). Stats rows are written in the same
-- transaction as the product rows that point at them (ProductRepository), which is why productos.ml_segmento_id references the STATS row and not
-- just the segment: a product can never name a node whose stats do not exist, and a stats row that some product still references cannot be deleted.
-- NULL ml_segmento_id means the product has not been scored against a segment (no segment, or scored before this migration); readers fall back to
-- the V170 group stats until F3 retires them.
CREATE TABLE segmento_precio_stats (
    segmento_id INTEGER          PRIMARY KEY REFERENCES segmento (id),
    n           INTEGER          NOT NULL DEFAULT 0,
    mean        BIGINT           NOT NULL DEFAULT 0,
    median      BIGINT           NOT NULL DEFAULT 0,
    mode        BIGINT           NOT NULL DEFAULT 0,
    std         BIGINT           NOT NULL DEFAULT 0,
    cv          DOUBLE PRECISION NOT NULL DEFAULT 0,
    q1          BIGINT           NOT NULL DEFAULT 0,
    q3          BIGINT           NOT NULL DEFAULT 0,
    iqr         BIGINT           NOT NULL DEFAULT 0,
    mad         BIGINT           NOT NULL DEFAULT 0,
    fence_low   BIGINT           NOT NULL DEFAULT 0,
    fence_high  BIGINT           NOT NULL DEFAULT 0,
    updated_at  TIMESTAMPTZ      NOT NULL DEFAULT now()
);

ALTER TABLE productos ADD COLUMN ml_segmento_id INTEGER REFERENCES segmento_precio_stats (segmento_id);

CREATE INDEX idx_productos_ml_segmento ON productos (ml_segmento_id) WHERE ml_segmento_id IS NOT NULL;
