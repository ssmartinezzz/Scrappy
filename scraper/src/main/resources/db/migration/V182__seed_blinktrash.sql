INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) VALUES
    ('Blinktrash', 'blinktrash', 'tiendanube', false, NULL, 'config')
ON CONFLICT DO NOTHING;

UPDATE sitio SET rubro_por_defecto = 'juguetes' WHERE sitio_key = 'blinktrash';

INSERT INTO marca (nombre) VALUES
    ('Playmobil'), ('Blokees'), ('McFarlane'), ('Jada'), ('Hot Toys'), ('Iron Studios'), ('Mezco'), ('Jazwares'), ('Kotobukiya'), ('Kaiyodo'), ('Joytoy'), ('Kenner'), ('Sideshow'), ('Max Factory'), ('Ultra Pro'), ('Dragon Shield'), ('Devir'), ('Konami')
ON CONFLICT DO NOTHING;

SELECT sembrar_subcategorias('Figura Coleccionable|Model Kit');
