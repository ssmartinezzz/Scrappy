-- V168__deporte_running_handball_escalada.sql
--
-- The sport leaves sub_categoria for apparel and footwear (user decision 2026-12-08) and lives only in productos.deporte, which until
-- now did not know three of the sports the sub used to carry: running, handball and escalada. This migration seeds those three rows of
-- the deporte domain table (3NF, FK of productos.deporte); without them sp_upsert_run would break the FK and, as the upsert swallows
-- SQL errors, show it as "0 nuevos". SportTaxonomy (Java) owns the keywords. No product is updated: rows get their deporte on the next
-- scrape or POST /ml/renormalizar, which run the same Java code.
INSERT INTO deporte (codigo, nombre) VALUES
    ('running',  'Running'),
    ('handball', 'Handball'),
    ('escalada', 'Escalada')
ON CONFLICT (codigo) DO NOTHING;
