ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica','kevingston','magento','sfcc','odoo',
                          'empretienda'));

INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES
    ('Tazas Rayuela', 'tazasrayuela', 'empretienda', false, 'hogar', 'config')
ON CONFLICT (nombre) DO NOTHING;

UPDATE sitio SET monomarca = true WHERE sitio_key = 'tazasrayuela';

INSERT INTO marca (nombre) VALUES ('Tazas Rayuela')
ON CONFLICT DO NOTHING;

WITH linea(l) AS (SELECT regexp_split_to_table('tazasrayuela|4614147|Box Navideños|Bazar|Mate y Accesorios;tazasrayuela|4082114|Vidrio|Bazar|Vaso y Copa;tazasrayuela|963943|Cerámica|Bazar|Taza y Jarro;tazasrayuela|2466300|Tazones|Bazar|Taza y Jarro;tazasrayuela|4590699|Ensaladeras y bowls|Bazar|Vajilla y Servicio;tazasrayuela|2466303|Mates|Bazar|Mate y Accesorios;tazasrayuela|3997008|Mates|Bazar|Mate y Accesorios;tazasrayuela|3997007|Mates de calabaza|Bazar|Mate y Accesorios;tazasrayuela|2054739|Mates Imperiales|Bazar|Mate y Accesorios;tazasrayuela|3790503|Bolsos y canastas materas|Bazar|Mate y Accesorios;tazasrayuela|4406548|Almohadon matero|Bazar|Mate y Accesorios;tazasrayuela|4406544|Yerberas y azucareras|Bazar|Mate y Accesorios;tazasrayuela|3997017|Set Materos|Bazar|Mate y Accesorios;tazasrayuela|3997016|Termos|Termo y Botella|Termo;tazasrayuela|963981|Tablas|Bazar|Utensilio de Cocina;tazasrayuela|3790504|Cuencos|Bazar|Vajilla y Servicio', ';')),
campo(f) AS (SELECT string_to_array(l, '|') FROM linea)
INSERT INTO sitio_categoria (sitio_key, origen_id, nombre, categoria, sub_categoria)
SELECT f[1], f[2]::int, f[3], f[4], f[5] FROM campo
ON CONFLICT (sitio_key, origen_id) DO UPDATE SET categoria = EXCLUDED.categoria, sub_categoria = EXCLUDED.sub_categoria;
