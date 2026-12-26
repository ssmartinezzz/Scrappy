INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES
    ('Lufit', 'lufit', 'tiendanube', false, NULL, 'config')
ON CONFLICT DO NOTHING;

UPDATE sitio SET monomarca = true WHERE sitio_key = 'lufit';

INSERT INTO marca (nombre) VALUES ('Lufit') ON CONFLICT DO NOTHING;
