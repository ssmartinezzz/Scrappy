ALTER TABLE sitio ADD COLUMN creado_en TIMESTAMPTZ NOT NULL DEFAULT now();

UPDATE sitio s
   SET creado_en = primera.started_at
  FROM (SELECT rs.sitio_key, min(r.started_at) AS started_at
          FROM scrape_run_site rs
          JOIN scrape_run r ON r.id = rs.scrape_run_id
         GROUP BY rs.sitio_key) primera
 WHERE primera.sitio_key = s.sitio_key;
