CREATE OR REPLACE FUNCTION sp_upsert_run(p_rows jsonb, p_include_visual boolean)
RETURNS jsonb AS $$
DECLARE
    r              jsonb;
    v_prev_precio  DOUBLE PRECISION;
    v_prev_existe  BOOLEAN;
    v_new_precio   DOUBLE PRECISION;
    v_nuevos       INTEGER := 0;
    v_actualizados INTEGER := 0;
    v_sin_cambios  INTEGER := 0;
    v_segmento     INTEGER;
    v_tipo         INTEGER;
    v_tipo_crudo   jsonb;
    v_sub          TEXT;
    v_sub_crudo    TEXT;
    v_cat_crudo    TEXT;
    v_subs_ajenas  TEXT[] := '{}';
    c_umbral_baja  CONSTANT DOUBLE PRECISION := 0.95;
    c_piso_baja    CONSTANT DOUBLE PRECISION := 0.10;
    v_baja_urls    TEXT[] := '{}';
    v_baja_prev    DOUBLE PRECISION[] := '{}';
    v_baja_nuevo   DOUBLE PRECISION[] := '{}';
    v_encoladas    INTEGER;
BEGIN
    FOR r IN SELECT * FROM jsonb_array_elements(p_rows)
    LOOP
        IF r->>'url' IS NULL OR r->>'url' = '' THEN
            CONTINUE;
        END IF;

        SELECT precio INTO v_prev_precio FROM productos WHERE url = r->>'url';
        v_prev_existe := FOUND;
        v_new_precio := (r->>'precio')::DOUBLE PRECISION;

        v_sub_crudo := r->>'subCategoria';
        v_cat_crudo := r->>'categoria';
        SELECT s.nombre INTO v_sub FROM sub_categoria s WHERE s.nombre = nullif(btrim(v_sub_crudo), '');
        IF v_sub IS NULL AND nullif(btrim(v_sub_crudo), '') IS NOT NULL THEN
            v_subs_ajenas := array_append(v_subs_ajenas, v_cat_crudo || '/' || v_sub_crudo);
        END IF;

        v_segmento := segmento_asegurar(v_cat_crudo, v_sub, nullif(r->>'segmentoCapacidad', ''));
        v_tipo_crudo := r->'tipoProducto';
        v_tipo := CASE WHEN jsonb_typeof(v_tipo_crudo) = 'object'
                       THEN tipo_producto_asegurar(v_tipo_crudo->>'categoria', v_tipo_crudo->>'marca',
                                                   v_tipo_crudo->>'modelo', v_tipo_crudo->>'clave',
                                                   v_tipo_crudo->>'etiqueta')
                  END;

        INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen)
        SELECT r->>'sitio',
               lower(regexp_replace(r->>'sitio', '[^a-zA-Z0-9]', '', 'g')),
               'tiendanube', false, NULL, 'historico'
        WHERE COALESCE(r->>'sitio', '') <> ''
        ON CONFLICT DO NOTHING;

        INSERT INTO productos (
            url, sitio, nombre, precio, precio_orig, imagen_url, categoria, genero,
            ml_score, ml_oferta, ml_tendencia, ml_segment, ml_zscore, ml_segmento_id,
            rubro, marca, gymrat, cantidad_unidades, sub_categoria, deporte, segmento_id, tipo_producto_id,
            activo, touched_at, created_at,
            en_stock, visto_en_stock_at, stock_chequeado_at
        ) VALUES (
            r->>'url', r->>'sitio', r->>'nombre', v_new_precio, (r->>'precioOrig')::DOUBLE PRECISION, r->>'imagenUrl',
            v_cat_crudo, r->>'genero',
            COALESCE((r->>'mlScore')::INTEGER, 50), COALESCE((r->>'mlOferta')::boolean, false),
            COALESCE(r->>'mlTendencia', ''), COALESCE(r->>'mlSegment', 'standard'),
            COALESCE((r->>'mlZscore')::DOUBLE PRECISION, 0.0),
            (SELECT t.segmento_id FROM segmento_precio_stats t JOIN segmento sg ON sg.id = t.segmento_id
             WHERE sg.slug = nullif(r->>'mlSegmento','')
               AND t.segmento_id IN (WITH RECURSIVE ruta(id) AS (
                       SELECT v_segmento
                       UNION ALL
                       SELECT sp.padre_id FROM segmento sp JOIN ruta ON sp.id = ruta.id WHERE sp.padre_id IS NOT NULL)
                   SELECT id FROM ruta)),
            COALESCE(r->>'rubro', 'indumentaria'), nullif(r->>'marca',''),
            COALESCE((r->>'gymrat')::boolean, false),
            COALESCE((r->>'cantidadUnidades')::INTEGER, 1), v_sub, nullif(r->>'deporte',''), v_segmento, v_tipo,
            true,
            (r->>'now')::timestamptz, (r->>'now')::timestamptz,
            (r->>'enStock')::boolean,
            CASE WHEN (r->>'enStock')::boolean THEN (r->>'now')::timestamptz END,
            CASE WHEN r->>'enStock' IS NOT NULL THEN (r->>'now')::timestamptz END
        )
        ON CONFLICT (url) DO UPDATE SET
            sitio             = EXCLUDED.sitio,
            nombre            = EXCLUDED.nombre,
            precio            = EXCLUDED.precio,
            precio_orig       = EXCLUDED.precio_orig,
            imagen_url        = EXCLUDED.imagen_url,
            categoria         = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.categoria ELSE productos.categoria END,
            genero            = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.genero ELSE productos.genero END,
            ml_score          = EXCLUDED.ml_score,
            ml_oferta         = EXCLUDED.ml_oferta,
            ml_tendencia      = EXCLUDED.ml_tendencia,
            ml_segment        = EXCLUDED.ml_segment,
            ml_zscore         = EXCLUDED.ml_zscore,
            ml_segmento_id    = EXCLUDED.ml_segmento_id,
            rubro             = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.rubro ELSE productos.rubro END,
            marca             = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.marca ELSE productos.marca END,
            gymrat            = EXCLUDED.gymrat,
            cantidad_unidades = EXCLUDED.cantidad_unidades,
            sub_categoria     = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.sub_categoria ELSE productos.sub_categoria END,
            deporte           = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.deporte ELSE productos.deporte END,
            segmento_id       = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.segmento_id ELSE productos.segmento_id END,
            tipo_producto_id  = CASE WHEN productos.bloqueado_por IS NULL THEN EXCLUDED.tipo_producto_id ELSE productos.tipo_producto_id END,
            activo            = true,
            touched_at        = EXCLUDED.touched_at,
            en_stock           = COALESCE(EXCLUDED.en_stock, productos.en_stock),
            visto_en_stock_at  = COALESCE(EXCLUDED.visto_en_stock_at, productos.visto_en_stock_at),
            stock_chequeado_at = COALESCE(EXCLUDED.stock_chequeado_at, productos.stock_chequeado_at);

        IF p_include_visual THEN
            INSERT INTO producto_visual (url, fit_id, estampado_id, escote_id, color_id)
            SELECT r->>'url', f.id, e.id, s.id, c.id
            FROM (SELECT 1) AS fila
            LEFT JOIN fit f ON f.nombre = nullif(r->>'fit', '')
            LEFT JOIN estampado e ON e.nombre = nullif(r->>'estampado', '')
            LEFT JOIN escote s ON s.nombre = nullif(r->>'escote', '')
            LEFT JOIN color c ON c.nombre = nullif(r->>'colorDominante', '')
            WHERE f.id IS NOT NULL OR e.id IS NOT NULL OR s.id IS NOT NULL OR c.id IS NOT NULL
            ON CONFLICT (url) DO UPDATE SET
                fit_id       = COALESCE(EXCLUDED.fit_id, producto_visual.fit_id),
                estampado_id = COALESCE(EXCLUDED.estampado_id, producto_visual.estampado_id),
                escote_id    = COALESCE(EXCLUDED.escote_id, producto_visual.escote_id),
                color_id     = COALESCE(EXCLUDED.color_id, producto_visual.color_id);
        END IF;

        DELETE FROM producto_talle WHERE url = r->>'url';
        INSERT INTO producto_talle (url, posicion, talle)
        SELECT r->>'url', t.ord::smallint, t.val
        FROM jsonb_array_elements_text(COALESCE(r->'talles', '[]'::jsonb)) WITH ORDINALITY AS t(val, ord)
        WHERE t.val <> '';

        DELETE FROM producto_badge WHERE url = r->>'url';
        INSERT INTO producto_badge (url, posicion, badge)
        SELECT r->>'url', b.ord::smallint, b.val
        FROM jsonb_array_elements_text(COALESCE(r->'mlBadges', '[]'::jsonb)) WITH ORDINALITY AS b(val, ord)
        WHERE b.val <> '';

        IF NOT v_prev_existe THEN
            v_nuevos := v_nuevos + 1;
            INSERT INTO precio_historico (url, precio, fecha)
            VALUES (r->>'url', v_new_precio, (r->>'fecha')::date)
            ON CONFLICT (url, fecha) DO NOTHING;
        ELSIF abs(v_prev_precio - v_new_precio) > 0.01 THEN
            v_actualizados := v_actualizados + 1;
            INSERT INTO precio_historico (url, precio, fecha)
            VALUES (r->>'url', v_new_precio, (r->>'fecha')::date)
            ON CONFLICT (url, fecha) DO UPDATE SET precio = EXCLUDED.precio;

            IF v_new_precio > 0
               AND v_new_precio < v_prev_precio * c_umbral_baja
               AND v_new_precio >= v_prev_precio * c_piso_baja THEN
                v_baja_urls  := array_append(v_baja_urls, r->>'url');
                v_baja_prev  := array_append(v_baja_prev, v_prev_precio);
                v_baja_nuevo := array_append(v_baja_nuevo, v_new_precio);
            END IF;
        ELSE
            v_sin_cambios := v_sin_cambios + 1;
        END IF;
    END LOOP;

    IF cardinality(v_baja_urls) > 0 THEN
        INSERT INTO notificacion_precio (usuario_id, url, precio_anterior, precio_nuevo)
        SELECT f.usuario_id, b.url, b.prev, b.nuevo
        FROM unnest(v_baja_urls, v_baja_prev, v_baja_nuevo) AS b(url, prev, nuevo)
        JOIN favoritos f ON f.url = b.url
        JOIN usuario u ON u.id = f.usuario_id
        WHERE u.activo AND u.email IS NOT NULL AND u.notificar_bajas_precio
        ON CONFLICT ON CONSTRAINT uq_notificacion_precio DO NOTHING;
        GET DIAGNOSTICS v_encoladas = ROW_COUNT;
        IF v_encoladas > 0 THEN
            PERFORM pg_notify('notificaciones', '');
        END IF;
    END IF;

    IF cardinality(v_subs_ajenas) > 0 THEN
        RAISE WARNING 'sp_upsert_run: % rows with a sub_categoria outside the vocabulary stored it as NULL (categoria/sub): %',
            cardinality(v_subs_ajenas), left((SELECT string_agg(DISTINCT x, ', ') FROM unnest(v_subs_ajenas) AS x), 500);
    END IF;

    RETURN jsonb_build_object(
        'nuevos', v_nuevos,
        'actualizados', v_actualizados,
        'sinCambios', v_sin_cambios
    );
END;
$$ LANGUAGE plpgsql;
