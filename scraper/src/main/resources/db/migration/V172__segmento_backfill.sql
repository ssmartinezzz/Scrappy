-- V172__segmento_backfill.sql
--
-- Assigns productos.segmento_id to the rows that exist before V171, with the SQL twin of SegmentoResolver: the leaf is the stored
-- categoria and sub_categoria plus the capacity bucket of the product's producto_attr_* row (segmento_capacidad_de reads the ranges of
-- segmento_cubeta). A product whose value falls outside every bucket, or whose family has no buckets, gets the sub node, or the categoria
-- node when it has no sub. Rows without categoria stay NULL. Idempotent: a second run finds every row already pointing at its leaf and
-- updates nothing.
UPDATE productos p
SET segmento_id = hoja.id
FROM (SELECT url, segmento_asegurar(categoria, sub_categoria, segmento_capacidad_de(url, categoria)) AS id
      FROM productos
      WHERE categoria IS NOT NULL) hoja
WHERE p.url = hoja.url
  AND p.segmento_id IS DISTINCT FROM hoja.id;
