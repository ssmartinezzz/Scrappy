ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica','kevingston','magento','sfcc','odoo',
                          'empretienda','flint'));

INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES
    ('Flint', 'flint', 'flint',   false, NULL, 'config'),
    ('ENA',   'ena',   'shopify', false, NULL, 'config')
ON CONFLICT (nombre) DO NOTHING;

UPDATE sitio SET monomarca = true, rubro_por_defecto = 'suplementos' WHERE sitio_key IN ('flint', 'ena');

INSERT INTO marca (nombre) VALUES ('Flint'), ('ENA')
ON CONFLICT DO NOTHING;
