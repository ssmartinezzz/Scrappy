-- V174__retire_grupo_precio_stats.sql
--
-- V170 persisted the price group the ML pipeline scored a product against (grupo_precio_stats + productos.ml_grupo), keyed by a text key the
-- Python pipeline built on its own, with no foreign key. V173 replaced it with segmento_precio_stats + productos.ml_segmento_id, keyed by the
-- segmento node (V171) and written in the same transaction as the products that point at it. Every reader now uses the segment: the catalog
-- rows and the product detail read segmento_precio_stats, the pipeline no longer emits a group key, and sp_upsert_run no longer writes
-- ml_grupo. Nothing references the group tables any more, so this migration removes them. grupo_precio_stats has only its primary key index
-- and no function or view uses it, so there is nothing else to retire.
DROP TABLE grupo_precio_stats;

ALTER TABLE productos DROP COLUMN ml_grupo;
