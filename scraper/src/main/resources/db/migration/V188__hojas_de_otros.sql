-- V188__hojas_de_otros.sql
--
-- 'Otros' in hogar, construccion and electrodomesticos came mostly from store leaves nobody had mapped. Homogeneous leaves of Easy, Oncity,
-- Cetrogar and Naldo now point at a categoria, five new categorias cover the groups without a home, and Java (RescateDeOtros) places the rows of
-- mixed leaves by name. Rows move on the next scrape or POST /ml/renormalizar. Rolled back by the block in docs/DATABASE.md. Re-runnable.
DO $v188$
DECLARE
    higiene CONSTANT text := 'Higiene Personal';
    seguridad CONSTANT text := 'Seguridad del Hogar';
    nuevas  CONSTANT text[] := string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';');
    hojas   CONSTANT text := 'easy|397|Celosias, rejillas y tapas|Rejilla y Desagüe|;easy|522|Sogas|Soga y Cadena|;easy|524|Accesorios|Soga y Cadena|;'
        || 'easy|479|Burletes y Zócalos|Burlete|;easy|115|Timbres, Porteros y Buzones|Seguridad del Hogar|;'
        || 'easy|426|Alarmas Sensores y Detectores|Seguridad del Hogar|;easy|490|Cajas de seguridad|Seguridad del Hogar|;'
        || 'easy|504|Soportes de TV|Soporte TV|;easy|537|Cartelería y Protección vial|Seguridad Vial|;easy|497|Molduras|Moldura|;'
        || 'easy|531|Patas|Herraje|;easy|481|Ruedas|Herraje|;easy|525|Conectores y Uniones|Fijación|;'
        || 'easy|398|Conexiones|Accesorio de Caño|;easy|570|Otras Maquinarias y Accesorios|Máquina de Jardín|;'
        || 'easy|356|Frentes y fachadas|Impermeabilizante|;easy|590|Accesorios|Cinta Adhesiva|;easy|48|Bazar|Bazar|;'
        || 'easy|464|Cortacerámicas|Herramienta Manual|;easy|422|Enchufes y fichas|Ficha y Prolongador|;'
        || 'oncity|208|Cuidado bucal|Higiene Personal|;oncity|209|Higiene femenina|Higiene Personal|;'
        || 'oncity|210|Limpieza Corporal|Higiene Personal|;oncity|195|Accesorios de afeitado y depilación|Higiene Personal|;'
        || 'oncity|164|Chupetes y mordillos|Artículo de Bebé|;oncity|401|Gimnasios para bebés|Artículo de Bebé|;'
        || 'oncity|404|Laberintos y Cubos Didácticos|Artículo de Bebé|;oncity|373|Cucharas|Bazar|;'
        || 'oncity|339|Accesorios para vinos|Bazar|;oncity|342|Cubeteras y hieleras|Bazar|;oncity|352|Secaplatos|Bazar|;'
        || 'oncity|371|Tenedores|Bazar|;oncity|389|Cajas fuertes|Seguridad del Hogar|;oncity|388|Alarmas|Seguridad del Hogar|;'
        || 'oncity|589|Sensores|Seguridad del Hogar|;oncity|230|Multigimnasios|Accesorio de Fitness|;'
        || 'oncity|236|Bandas de resistencia|Accesorio de Fitness|;oncity|243|Sogas para saltar|Accesorio de Fitness|;'
        || 'oncity|229|Elípticos y Escaladores|Accesorio de Fitness|;oncity|324|Pistolas para pintar|Herramienta Eléctrica|;'
        || 'oncity|552|Aerosoles|Pintura|;oncity|288|Picadoras y Ralladores eléctricos|Licuadora y Procesadora|;'
        || 'oncity|80|Luces de exterior|Iluminación de Exterior|;oncity|79|Luces de emergencia|Iluminación|Luz de Emergencia;'
        || 'cetrogar|91|Utensilios de cocina|Bazar|;cetrogar|165|Multistylers|Cuidado Personal|;'
        || 'cetrogar|205|Cascos|Accesorio de Auto|Accesorio de Moto;naldo|32|Soportes y Accesorios|Soporte TV|;'
        || 'naldo|78|Planchas|Plancha y Costura|;naldo|900035|Aparejos|Herramienta Eléctrica|';
BEGIN
    INSERT INTO categoria (nombre, indice)
    SELECT n.nombre, NULL FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (nombre) DO NOTHING;

    INSERT INTO categoria_rubro (categoria, sub_categoria, rubro)
    SELECT n.nombre, '', CASE n.nombre WHEN higiene THEN 'belleza' WHEN seguridad THEN 'hogar' ELSE 'construccion' END
      FROM unnest(nuevas) AS n (nombre)
    ON CONFLICT (categoria, sub_categoria) DO UPDATE SET rubro = EXCLUDED.rubro;

    INSERT INTO sitio_categoria (sitio_key, origen_id, nombre, categoria, sub_categoria)
    SELECT f[1], f[2]::int, f[3], f[4], NULLIF(f[5], '')
      FROM (SELECT string_to_array(h, '|') AS f FROM unnest(string_to_array(hojas, ';')) AS h) AS campo
    ON CONFLICT (sitio_key, origen_id) DO UPDATE SET categoria = EXCLUDED.categoria, sub_categoria = EXCLUDED.sub_categoria;
END
$v188$;
