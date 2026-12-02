CREATE OR REPLACE FUNCTION sp_upsert_promos(p_promos jsonb, p_sitios text[])
RETURNS integer AS $$
DECLARE
    v_now       TIMESTAMPTZ := clock_timestamp();
    v_promos    INTEGER := 0;
BEGIN
    IF p_promos IS NOT NULL AND jsonb_array_length(p_promos) > 0 THEN
        IF EXISTS (SELECT 1
                   FROM jsonb_to_recordset(p_promos) AS r(red text)
                   LEFT JOIN medio_pago mr ON mr.nombre = r.red
                   WHERE COALESCE(r.red, '') <> '' AND mr.tipo IS DISTINCT FROM 'tarjeta') THEN
            RAISE EXCEPTION 'red must name a medio_pago of tipo tarjeta';
        END IF;

        INSERT INTO medio_pago (nombre, tipo)
        SELECT DISTINCT ON (r."medioPago") r."medioPago", COALESCE(r."tipoMedio", 'medio')
        FROM jsonb_to_recordset(p_promos) AS r("medioPago" text, "tipoMedio" text)
        WHERE COALESCE(r."medioPago", '') <> ''
        ORDER BY r."medioPago"
        ON CONFLICT (nombre) DO NOTHING;

        INSERT INTO promo_financiacion
            (sitio_key, medio_pago_id, red_medio_pago_id, tipo, cuotas, pct, alcance,
             vigencia_desde, vigencia_hasta, texto_fuente, activo, primer_visto_at, visto_at)
        SELECT DISTINCT ON (s.sitio_key, m.id, COALESCE(mr.id, 0), r.tipo, r.alcance, COALESCE(r.cuotas, 0), COALESCE(r.pct, 0))
               s.sitio_key, m.id, mr.id, r.tipo, r.cuotas, r.pct, r.alcance,
               r."vigenciaDesde", r."vigenciaHasta", r."textoFuente", true, v_now, v_now
        FROM jsonb_to_recordset(p_promos) AS r(sitio text, "medioPago" text, red text, tipo text, cuotas smallint,
             pct numeric, alcance text, "vigenciaDesde" date, "vigenciaHasta" date, "textoFuente" text)
        JOIN sitio s      ON s.nombre = r.sitio
        JOIN medio_pago m ON m.nombre = r."medioPago"
        LEFT JOIN medio_pago mr ON mr.nombre = NULLIF(r.red, '')
        ORDER BY s.sitio_key, m.id, COALESCE(mr.id, 0), r.tipo, r.alcance, COALESCE(r.cuotas, 0), COALESCE(r.pct, 0)
        ON CONFLICT (sitio_key, medio_pago_id, COALESCE(red_medio_pago_id, 0), tipo, alcance, COALESCE(cuotas, 0), COALESCE(pct, 0))
        DO UPDATE SET activo = true,
                      visto_at = EXCLUDED.visto_at,
                      vigencia_desde = EXCLUDED.vigencia_desde,
                      vigencia_hasta = EXCLUDED.vigencia_hasta,
                      texto_fuente = EXCLUDED.texto_fuente;
        GET DIAGNOSTICS v_promos = ROW_COUNT;

        INSERT INTO promo_financiacion_producto (promo_id, url, visto_at)
        SELECT DISTINCT p.id, u.url, v_now
        FROM jsonb_to_recordset(p_promos) AS r(sitio text, "medioPago" text, red text, tipo text, cuotas smallint,
             pct numeric, alcance text, urls jsonb)
        JOIN sitio s      ON s.nombre = r.sitio
        JOIN medio_pago m ON m.nombre = r."medioPago"
        LEFT JOIN medio_pago mr ON mr.nombre = NULLIF(r.red, '')
        JOIN promo_financiacion p
          ON p.sitio_key = s.sitio_key AND p.medio_pago_id = m.id
         AND COALESCE(p.red_medio_pago_id, 0) = COALESCE(mr.id, 0) AND p.tipo = r.tipo
         AND p.alcance = r.alcance
         AND COALESCE(p.cuotas, 0) = COALESCE(r.cuotas, 0) AND COALESCE(p.pct, 0) = COALESCE(r.pct, 0)
        CROSS JOIN LATERAL jsonb_array_elements_text(COALESCE(r.urls, '[]'::jsonb)) AS u(url)
        JOIN productos pr ON pr.url = u.url
        WHERE r.alcance = 'producto'
        ON CONFLICT (promo_id, url) DO UPDATE SET visto_at = EXCLUDED.visto_at;
    END IF;

    IF p_sitios IS NOT NULL AND cardinality(p_sitios) > 0 THEN
        UPDATE promo_financiacion p
        SET activo = false
        FROM sitio s
        WHERE s.sitio_key = p.sitio_key AND s.nombre = ANY(p_sitios)
          AND p.activo AND p.visto_at < v_now;

        DELETE FROM promo_financiacion_producto l
        USING promo_financiacion p, sitio s
        WHERE p.id = l.promo_id AND s.sitio_key = p.sitio_key AND s.nombre = ANY(p_sitios)
          AND l.visto_at < v_now;
    END IF;

    RETURN v_promos;
END;
$$ LANGUAGE plpgsql;
